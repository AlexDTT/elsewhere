package io.github.alexdtt.elsewhere.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchAndLayoutTest {
    private fun search(query: String, vararg names: String) = searchByLabel(names.toList(), query) { it }

    @Test fun `empty search keeps everything in order`() =
        assertEquals(listOf("B", "A"), search("  ", "B", "A"))

    @Test fun `search ignores case and accents`() {
        assertEquals(listOf("Câmara"), search("camara", "Câmara", "Maps"))
        assertEquals(listOf("Camara"), search("CÂM", "Camara", "Maps"))
    }

    @Test fun `best matches come first`() =
        assertEquals(listOf("Maps", "Google Maps", "Bitmaps"), search("map", "Bitmaps", "Google Maps", "Maps"))

    @Test fun `unknown name finds nothing`() = assertEquals(emptyList<String>(), search("zzz", "Maps"))

    @Test fun `moving to the dock takes an app out of the grid`() =
        assertEquals(HomeLayout(listOf("b", "a"), emptyList()), HomeLayout(listOf("b"), listOf("a")).withInDock("a", setOf("a", "b")))

    @Test fun `full dock and grid refuse more`() {
        val ids = (1..HomeLayout.GRID_SIZE).map { "$it" }
        assertNull(HomeLayout(grid = ids).withInGrid("x", ids.toSet()))
        assertNull(HomeLayout(dock = ids.take(4)).withInDock("x", ids.toSet()))
    }

    @Test fun `uninstalled apps do not take up space`() {
        val ids = listOf("1", "2", "3", "4")
        assertEquals(listOf("1", "2", "3", "x"), HomeLayout(dock = ids).withInDock("x", setOf("1", "2", "3", "x"))?.dock)
    }
}
