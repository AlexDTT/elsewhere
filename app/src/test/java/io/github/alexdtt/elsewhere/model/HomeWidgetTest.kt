package io.github.alexdtt.elsewhere.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetTest {
    private var number = 0
    private fun widget(size: TileSize) = HomeWidget(++number, size, "a.b/.C").id
    private fun apps(count: Int) = (1..count).map { "app$it/Main" }

    @Test fun `a widget survives being saved as text and nonsense is refused`() {
        val widget = HomeWidget(12, TileSize.WIDE, "com.a/com.a.Main\$In:ner")
        assertEquals(widget, HomeWidget.parse(widget.id))
        for (bad in listOf("a.b/Main", "widget:", "widget:x:WIDE:a/b", "widget:1:HUGE:a/b", "widget:1:LARGE:a/b", "widget:1:WIDE", "widget:1:WIDE:ab"))
            assertNull(bad, HomeWidget.parse(bad))
    }

    @Test fun `apps flow around widgets`() {
        assertEquals(listOf(0, 1, 2, 3, 4), HomeLayout.arrange(apps(5), split = false))
        assertEquals(listOf(0, 2, 3, 6, 7, 8), HomeLayout.arrange(listOf(widget(TileSize.SMALL)) + apps(5), split = false))
        assertEquals(listOf(0, 1, 2, 3, 4, 12), HomeLayout.arrange(apps(4) + widget(TileSize.WIDE) + "x/Main", split = false))
        assertEquals(listOf(0, 1, 4, 5, 2), HomeLayout.arrange(apps(4) + widget(TileSize.TALL), split = false))
        assertEquals(listOf(0, 2), HomeLayout.arrange(listOf(widget(TileSize.SMALL), widget(TileSize.SMALL)), split = false))
    }

    @Test fun `everything that has enough cells fits without overlapping`() {
        val sizes = HomeWidget.SIZES
        val mixes = listOf(emptyList<TileSize>()) + sizes.map(::listOf) + sizes.flatMap { a -> sizes.map { listOf(a, it) } } +
            listOf(List(3) { TileSize.SMALL }, List(4) { TileSize.SMALL }, listOf(TileSize.SMALL, TileSize.WIDE, TileSize.SMALL))
        for (mix in mixes) {
            val room = HomeLayout.GRID_SIZE - mix.sumOf { it.columns * it.rows * 4 }
            // A wide and a tall one cross each other wherever they are.
            if (room < 0 || TileSize.WIDE in mix && TileSize.TALL in mix) { assertNull("$mix", HomeLayout.arrange(mix.map(::widget), split = false)); continue }
            for (first in 0..room) for (between in listOf(0, room - first)) {
                val widgets = mix.map(::widget)
                val grid = apps(first) + widgets.take(1) + (1..between).map { "between$it/Main" } + widgets.drop(1)
                val starts = HomeLayout.arrange(grid, split = false)
                assertNotNull("$mix after $first", starts)
                val cells = grid.zip(starts!!).flatMap { (id, start) ->
                    val widget = HomeWidget.parse(id) ?: return@flatMap listOf(start)
                    assertTrue(start % 4 + widget.columns <= 4)
                    (0 until widget.rows).flatMap { row -> (0 until widget.columns).map { start + row * 4 + it } }
                }
                assertEquals("$mix after $first", cells.size, cells.toSet().size)
                assertTrue(cells.all { it in 0 until HomeLayout.GRID_SIZE })
            }
            val full = apps(room) + mix.map(::widget)
            assertNull(HomeLayout(grid = full).withInGrid("one/more", full.toSet()))
        }
    }

    @Test fun `a clock in the middle leaves two halves`() {
        val sizes = listOf(TileSize.SMALL, TileSize.WIDE)
        val mixes = listOf(emptyList<TileSize>()) + sizes.map(::listOf) + sizes.flatMap { a -> sizes.map { listOf(a, it) } } +
            listOf(List(3) { TileSize.SMALL }, List(4) { TileSize.SMALL }, listOf(TileSize.SMALL, TileSize.WIDE, TileSize.SMALL))
        for (mix in mixes) {
            val room = HomeLayout.GRID_SIZE - mix.sumOf { it.columns * it.rows * 4 }
            for (first in 0..room) {
                val grid = apps(first) + mix.map(::widget) + (1..room - first).map { "after$it/Main" }
                val starts = HomeLayout.arrange(grid, split = true)
                assertNotNull("$mix after $first", starts)
                grid.zip(starts!!).forEach { (id, start) -> if (HomeWidget.parse(id) != null) assertTrue("$mix", start / 4 in listOf(0, 2)) }
            }
        }
        assertNull(HomeLayout.arrange(listOf(widget(TileSize.TALL)), split = true))
    }

    @Test fun `the clock only goes to the middle without a tall widget`() {
        val middle = HomeLook(height = ClockHeight.MIDDLE)
        val tall = widget(TileSize.TALL)
        val layout = HomeLayout(grid = listOf("a/Main", tall))
        assertNull(layout.withLook(middle, layout.grid.toSet()))
        assertEquals(ClockHeight.BOTTOM, layout.withLook(HomeLook(height = ClockHeight.BOTTOM), emptySet())?.look?.height)
        assertEquals(HomeLayout(grid = listOf("a/Main"), look = middle), layout.withLook(middle, setOf("a/Main")))
        assertNull(HomeLayout(look = middle).withInGrid(tall, setOf(tall)))
        assertEquals(listOf("b/Main"), HomeLayout(grid = listOf("a/Main", "b/Main"), look = middle).without("a/Main").grid)
        assertEquals(middle, HomeLayout(grid = listOf("a/Main"), look = middle).without("a/Main").look)
        assertEquals(listOf("a/Main"), SavedSetup(layout.copy(look = middle), Rules(), emptyList()).checked().layout.grid)
    }

    @Test fun `the look survives being saved and starts as it always was`() {
        val look = HomeLook(ClockHeight.BOTTOM, ClockSide.LEFT, ClockSize.SMALL, ClockColor.SAND, ClockFont.SERIF, showsDate = false, showsAppNames = false)
        assertEquals(look, HomeLook.from(look.toTexts()))
        assertEquals(HomeLook(), HomeLook.from(emptyMap()))
        assertEquals(HomeLook(), HomeLook.from(HomeLook().toTexts().mapValues { "new" }))
    }

    @Test fun `a widget changes size in its place only when there is room`() {
        val small = HomeWidget(1, TileSize.SMALL, "a.b/.C")
        val wide = small.copy(size = TileSize.WIDE)
        val roomy = HomeLayout(grid = listOf("x/Main", small.id, "y/Main"))
        assertEquals(listOf("x/Main", wide.id, "y/Main"), roomy.replaced(small.id, wide.id, roomy.grid.toSet())?.grid)
        val full = HomeLayout(grid = apps(12) + small.id)
        assertNull(full.replaced(small.id, wide.id, full.grid.toSet()))
        assertNull(roomy.replaced("gone", wide.id, roomy.grid.toSet()))
    }

    @Test fun `a finger over any part of a widget points at it`() {
        val wide = widget(TileSize.WIDE)
        val grid = listOf("a/Main", "b/Main", wide, "c/Main")
        assertEquals("b/Main", HomeLayout.at(grid, 0, 1, split = false))
        assertEquals("c/Main", HomeLayout.at(grid, 0, 2, split = false))
        assertEquals(wide, HomeLayout.at(grid, 0, 3, split = false))
        assertEquals(wide, HomeLayout.at(grid, 2, 3, split = false))
        assertNull(HomeLayout.at(grid, 3, 0, split = false))
    }

    @Test fun `groups and widgets in search share one order`() {
        val names = Category.entries.map { it.name }
        val shown = names.toSet()
        val first = HomeWidget(1, TileSize.WIDE, "a.b/.C")
        val second = HomeWidget(2, TileSize.SMALL, "a.b/.D")
        assertEquals(names, SearchGroups().tiles(shown))
        val groups = SearchGroups().withWidget(first).withWidget(second)
        assertEquals(listOf(second.id, first.id) + names, groups.tiles(shown + first.id + second.id))
        assertEquals(names, groups.tiles(shown))
        assertEquals(listOf(second.id, names[0], first.id), groups.placed(first.id, names[1]).tiles(shown + first.id + second.id).take(3))
        assertEquals(first.id, groups.placed(first.id, null).tiles(shown + first.id).last())
        assertEquals(listOf(names[2], names[0], names[1]), SearchGroups().placed(names[2], names[0]).tiles(shown).take(3))
        val tall = first.copy(size = TileSize.TALL)
        assertEquals(listOf(second, tall), groups.replaced(first, tall).widgets)
        assertEquals(listOf(second), groups.without(first).widgets)
    }

    @Test fun `every step moves a tile where it can be seen`() {
        val small = TileSize.SMALL
        val wide = TileSize.WIDE
        assertEquals(1, nextPlace(listOf(small, small), 0, later = true))
        assertNull(nextPlace(listOf(small, small), 0, later = false))
        // Behind one small tile, a second one fills the gap and the wide one stays put.
        val sizes = listOf(small, wide, small, small)
        assertEquals(3, nextPlace(sizes, 1, later = true))
        assertEquals(0, nextPlace(sizes, 1, later = false))
        assertNull(nextPlace(listOf(small, wide, small), 1, later = true))
        assertNull(nextPlace(listOf(wide), 0, later = true))
    }

    @Test fun `the order in search survives being saved and nonsense is left out`() {
        val widget = HomeWidget(1, TileSize.WIDE, "a.b/.C")
        val groups = SearchGroups().withWidget(widget).placed(Category.entries[3].name, widget.id)
        assertEquals(groups, SearchGroups.from(groups.toTexts()))
        val messy = listOf(widget.id, "NEW_GROUP", widget.copy(size = TileSize.TALL).id, "widget:x", Category.entries[0].name, Category.entries[0].name)
        assertEquals(listOf(widget.id, Category.entries[0].name), SearchGroups.from(mapOf("order" to messy.joinToString("\n"))).order)
    }

    @Test fun `a widget in a file has only one place`() {
        val home = HomeWidget(1, TileSize.SMALL, "a.b/.C")
        val other = HomeWidget(2, TileSize.SMALL, "a.b/.C")
        val setup = SavedSetup(HomeLayout(grid = listOf(home.id)), Rules(), emptyList(), SearchGroups().withWidget(home).withWidget(other)).checked()
        assertEquals(listOf(home), setup.layout.widgets)
        assertEquals(listOf(other), setup.groups.widgets)
    }

    @Test fun `a file with too much or twice the same widget is put right`() {
        val wide = HomeWidget(1, TileSize.WIDE, "a.b/.C")
        val messy = HomeLayout(listOf(wide.id, "d/Main"), listOf(wide.id, wide.copy(size = TileSize.SMALL).id) + apps(20))
        assertEquals(HomeLayout(listOf("d/Main"), listOf(wide.id) + apps(8)), SavedSetup(messy, Rules(), emptyList()).checked().layout)
    }
}
