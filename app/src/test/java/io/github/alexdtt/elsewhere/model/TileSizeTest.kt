package io.github.alexdtt.elsewhere.model

import io.github.alexdtt.elsewhere.model.TileSize.LARGE
import io.github.alexdtt.elsewhere.model.TileSize.SMALL
import io.github.alexdtt.elsewhere.model.TileSize.TALL
import io.github.alexdtt.elsewhere.model.TileSize.WIDE
import org.junit.Assert.assertEquals
import org.junit.Test

class TileSizeTest {
    @Test fun `small tiles fill the rows in order`() =
        assertEquals(listOf(Spot(0, 0), Spot(1, 0), Spot(0, 1)), placeTiles(listOf(SMALL, SMALL, SMALL)))

    @Test fun `a later small tile fills the gap a wide one leaves`() =
        assertEquals(listOf(Spot(0, 0), Spot(0, 1), Spot(1, 0)), placeTiles(listOf(SMALL, WIDE, SMALL)))

    @Test fun `small tiles stack beside a tall one`() =
        assertEquals(listOf(Spot(0, 0), Spot(1, 0), Spot(1, 1), Spot(0, 2)), placeTiles(listOf(TALL, SMALL, SMALL, LARGE)))

    @Test fun `no two tiles ever share a square`() {
        val sizes = TileSize.entries
        for (a in sizes) for (b in sizes) for (c in sizes) for (d in sizes) for (e in sizes) {
            val all = listOf(a, b, c, d, e)
            val squares = placeTiles(all).zip(all).flatMap { (spot, size) ->
                (0 until size.columns).flatMap { x -> (0 until size.rows).map { y -> spot.column + x to spot.row + y } }
            }
            assertEquals("$all", squares.size, squares.toSet().size)
            assertEquals("$all", true, squares.all { it.first < TileSize.ACROSS })
        }
    }
}
