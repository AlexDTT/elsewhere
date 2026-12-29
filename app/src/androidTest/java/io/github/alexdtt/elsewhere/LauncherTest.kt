package io.github.alexdtt.elsewhere

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import io.github.alexdtt.elsewhere.data.AppRepository
import io.github.alexdtt.elsewhere.data.RulesStore
import io.github.alexdtt.elsewhere.data.SetupStore
import io.github.alexdtt.elsewhere.model.DAY_MINUTES
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.Rules
import java.util.Calendar
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The whole launcher with this device's real apps. Contacts stands in for a distracting app. */
class LauncherTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val target = "Contacts"
    private val always = "Settings"
    private val packageName by lazy { AppRepository(context).load().all.first { it.label == target }.packageName }

    @Before @After fun clear() = clearSavedData()

    /** A time range that starts [from] and ends [to] minutes from now. */
    private fun around(from: Int, to: Int): String {
        val now = Calendar.getInstance().run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }
        return Hours((now + from).mod(DAY_MINUTES), (now + to).mod(DAY_MINUTES)).toString()
    }

    private val nightNow get() = Rules.NIGHT to around(-60, 60)
    private val nightLater get() = Rules.NIGHT to around(300, 600)

    private fun searchWith(group: Group, vararg hours: Pair<String, String>, check: () -> Unit) {
        SetupStore(context).save(null)
        RulesStore(context).save(Rules(mapOf(Rules.appKey(packageName) to group.name, *hours)))
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.onNodeWithText("Search").performClick()
            type(always)
            rule.waitUntil(10_000) { rule.onAllNodesWithText(always).fetchSemanticsNodes().size > 1 } // Field and result.
            check()
        }
    }

    private fun type(text: String) = rule.onNode(hasSetTextAction()).performTextInput(text)

    private fun findTarget() {
        rule.onNode(hasSetTextAction()).performTextReplacement(target)
        rule.waitForIdle()
    }

    private fun results() = rule.onAllNodesWithText(target).fetchSemanticsNodes().size - 1

    /** From the first launch to the home screen, closing the launcher halfway. */
    @Test fun theSetupRunsOnce() {
        ActivityScenario.launch(MainActivity::class.java).use {
            press("Start")
            rule.waitUntil(10_000) { rule.onAllNodesWithText("Suggested").fetchSemanticsNodes().isNotEmpty() }
            press("Continue")
            rule.onNodeWithText("Hide them at night").assertIsDisplayed().performClick()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.onNodeWithText("Hide them at night").assertIsDisplayed()
            rule.onNodeWithText("From").assertDoesNotExist() // Still switched off.
            press("Continue")
            press("Skip")
            press("Got it")
            val ends = listOf("Not now", "Done") // Depends on whether this device already uses it as its home app.
            rule.waitUntil(10_000) { ends.any { rule.onAllNodesWithText(it).fetchSemanticsNodes().size == 1 } }
            press(ends.first { rule.onAllNodesWithText(it).fetchSemanticsNodes().size == 1 })
            rule.waitUntil(10_000) { rule.onAllNodesWithText("Search").fetchSemanticsNodes().isNotEmpty() }
        }
        val night = RulesStore(context).load().night
        check(night.start == night.end) { "night hours are on" }
        ActivityScenario.launch(MainActivity::class.java).use { rule.onNodeWithText("Search").assertIsDisplayed() }
    }

    private fun press(text: String) {
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().size == 1 }
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    @Test fun messagingAppsWaitDuringTheDay() = searchWith(Group.MESSAGING, nightLater) {
        findTarget()
        rule.onAllNodesWithText(target)[1].performClick()
        rule.onNodeWithText("Never mind").assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Search").assertIsDisplayed()
    }

    @Test fun distractingAppsAreHiddenAtNight() {
        for (group in listOf(Group.MESSAGING, Group.BROWSER, Group.SCROLLING)) {
            searchWith(group, nightNow, Rules.WINDOW to around(-60, 60)) {
                findTarget()
                check(results() == 0) { "$group app is visible at night" }
            }
        }
    }

    @Test fun scrollingAppsFollowTheirWindow() {
        searchWith(Group.SCROLLING, nightLater, Rules.WINDOW to around(-60, 60)) {
            findTarget()
            check(results() == 1) { "hidden inside its window" }
        }
        searchWith(Group.SCROLLING, nightLater, Rules.WINDOW to around(60, 120)) {
            findTarget()
            check(results() == 0) { "visible outside its window" }
        }
    }
}
