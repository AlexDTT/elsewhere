package io.github.alexdtt.elsewhere.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val rules = Rules()
    private val now = 1_000_000L
    private fun Rules.withNight(hours: Hours, now: Long) = with(chooseNight(hours, now), now)
    private fun Rules.withWindow(hours: Hours, now: Long) = with(chooseWindow(hours, now), now)
    private fun at(hour: Int, minute: Int = 0) = hour * 60 + minute
    private fun check(group: Group, vararg expected: Pair<Int, Access>) =
        expected.forEach { (minute, access) -> assertEquals("$group at $minute", access, rules.access(group, minute)) }

    @Test fun `normal apps are always available`() =
        (0 until DAY_MINUTES).forEach { assertEquals(Access.NORMAL, rules.access(Group.NORMAL, it)) }

    @Test fun `messaging and browsers wait by day and hide at night`() =
        listOf(Group.MESSAGING, Group.BROWSER).forEach {
            check(it, at(6, 59) to Access.HIDDEN, at(7) to Access.WAIT, at(21, 59) to Access.WAIT,
                at(22) to Access.HIDDEN, at(0) to Access.HIDDEN)
        }

    @Test fun `scrolling apps only appear in their window`() =
        check(Group.SCROLLING, at(12) to Access.HIDDEN, at(17, 59) to Access.HIDDEN, at(18) to Access.WAIT,
            at(18, 59) to Access.WAIT, at(19) to Access.HIDDEN, at(23) to Access.HIDDEN)

    @Test fun `night wins over the scrolling window`() {
        val late = rules.withWindow(Hours(at(21), at(23)), now)
        assertEquals(Access.WAIT, late.access(Group.SCROLLING, at(21, 30)))
        assertEquals(Access.HIDDEN, late.access(Group.SCROLLING, at(22, 30)))
    }

    @Test fun `equal times mean never`() = (0 until DAY_MINUTES).forEach { assertFalse(it in Hours(60, 60)) }

    @Test fun `stricter changes apply at once`() {
        assertEquals(Hours(at(21), at(7)), rules.withNight(Hours(at(21), at(7)), now).night)
        assertEquals(Hours(at(18), at(18, 30)), rules.withWindow(Hours(at(18), at(18, 30)), now).window)
        assertEquals(Group.SCROLLING, rules.with(rules.chooseGroup("a", Group.NORMAL, Group.SCROLLING, now), now).group("a", Group.NORMAL))
    }

    private val longer = Hours(at(22), at(18))

    @Test fun `showing apps for longer or at other times is looser`() {
        for (hours in listOf(Hours(at(23), at(7)), Hours(at(22), at(6)), Hours(at(21), at(6)), Hours(0, 0)))
            assertTrue("$hours", rules.chooseNight(hours, now).isLooser)
        for (hours in listOf(rules.night, Hours(at(21), at(7)), longer))
            assertFalse("$hours", rules.chooseNight(hours, now).isLooser)
        assertTrue(rules.chooseWindow(Hours(at(20), at(21)), now).isLooser)
        assertTrue(rules.chooseWindow(Hours(at(17), at(19)), now).isLooser)
        assertFalse(rules.chooseWindow(Hours(at(18), at(18, 30)), now).isLooser)
    }

    @Test fun `a confirmed looser choice applies and cannot be undone into something else`() {
        val late = rules.withNight(Hours(at(23), at(7)), now)
        assertEquals(Hours(at(23), at(7)), late.night)
        assertTrue(late.undo.isEmpty())
    }

    @Test fun `a stricter change can be undone for ten minutes`() {
        val strict = rules.withNight(longer, now)
        assertEquals(longer, strict.night)
        assertEquals(rules.night, strict.undone(Rules.NIGHT, now + UNDO_TIME_MS - 1).night)
        assertEquals(longer, strict.undone(Rules.NIGHT, now + UNDO_TIME_MS).night)
    }

    @Test fun `picking the old hours again within ten minutes needs no question`() {
        val strict = rules.withNight(Hours(at(21), at(7)), now).withNight(Hours(at(21), at(18)), now + 1)
        val half = strict.chooseNight(longer, now + 2)
        assertFalse(half.isLooser)
        val back = strict.with(half, now + 2).chooseNight(rules.night, now + 3)
        assertFalse(back.isLooser)
        val done = strict.with(half, now + 2).with(back, now + 3)
        assertEquals(rules.night, done.night)
        assertTrue(done.undo.isEmpty())
        assertTrue(strict.chooseNight(rules.night, now + UNDO_TIME_MS).isLooser)
    }

    @Test fun `a second stricter change does not extend the undo`() {
        val strict = rules.withNight(Hours(at(21), at(7)), now).withNight(Hours(at(21), at(18)), now + UNDO_TIME_MS - 1)
        assertEquals(strict.night, strict.undone(Rules.NIGHT, now + UNDO_TIME_MS).night)
    }

    @Test fun `other rules still ask while longer night hours cover them`() {
        val hidden = rules.withNight(Hours(at(22), at(21)), now)
        assertTrue(hidden.chooseWindow(Hours(at(8), at(19)), now + 1).isLooser)
        assertTrue(hidden.chooseGroup("feed", Group.SCROLLING, Group.MESSAGING, now + 1).isLooser)
    }

    @Test fun `every group change that could show an app more is looser`() {
        for (from in Group.entries) for (to in Group.entries) {
            val more = (0 until DAY_MINUTES).any { rules.access(to, it) > rules.access(from, it) }
            if (more) assertTrue("$from to $to", rules.chooseGroup("a", from, to, now).isLooser)
        }
        assertTrue(rules.chooseGroup("a", Group.BROWSER, Group.MESSAGING, now).isLooser)
    }

    @Test fun `known apps get the right group`() {
        assertEquals(Group.MESSAGING, Rules.defaultGroup("com.instagram.android", false))
        assertEquals(Group.SCROLLING, Rules.defaultGroup("com.zhiliaoapp.musically", false))
        assertEquals(Group.BROWSER, Rules.defaultGroup("some.browser", true))
        assertEquals(Group.NORMAL, Rules.defaultGroup("com.whatsapp", false))
    }

    @Test fun `damaged times fall back to the defaults`() =
        assertEquals(rules.night, Rules(mapOf(Rules.NIGHT to "oops")).night)

    @Test fun `betting apps always wait but are never hidden`() {
        val betting = "com.example.bet365"
        val group = Rules.defaultGroup(betting, isBrowser = false)
        listOf(betting, "com.example.Betano", "example.betclic.app").forEach {
            assertEquals(it, Group.SHORT_WAIT, Rules.defaultGroup(it, isBrowser = false))
        }
        assertTrue((0 until DAY_MINUTES).all { Rules().access(group, it) == Access.WAIT })
        // Adding the wait is stricter, so it is immediate. Removing it asks first.
        assertFalse(rules.chooseGroup("a.b", Group.NORMAL, Group.SHORT_WAIT, now).isLooser)
        assertTrue(rules.chooseGroup(betting, group, Group.NORMAL, now).isLooser)
    }

    @Test fun `the longer list only counts for setups made with it`() {
        val youtube = "com.google.android.youtube"
        assertEquals(Group.MESSAGING, Rules(mapOf(Rules.SETUP to Rules.LONG_LIST)).group(youtube, Group.NORMAL))
        assertEquals(Group.NORMAL, Rules(mapOf(Rules.SETUP to "done")).group(youtube, Group.NORMAL))
        assertEquals(Group.NORMAL, Rules().group(youtube, Group.NORMAL))
    }
}
