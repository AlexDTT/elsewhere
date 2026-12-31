package io.github.alexdtt.elsewhere.model

/** How many squares a group takes on the search screen. */
enum class TileSize(val columns: Int, val rows: Int) {
    SMALL(1, 1), WIDE(2, 1), TALL(1, 2), LARGE(2, 2);

    companion object {
        /** How many squares fit side by side. */
        const val ACROSS = 2
    }
}

data class Spot(val column: Int, val row: Int)

/** Gives each tile the first free spot it fits in, so a later small one can fill a gap. */
fun placeTiles(sizes: List<TileSize>): List<Spot> {
    val taken = mutableSetOf<Spot>()
    return sizes.map { size ->
        fun squares(at: Spot) = (0 until size.rows).flatMap { row -> (0 until size.columns).map { Spot(at.column + it, at.row + row) } }
        generateSequence(0) { it + 1 }
            .flatMap { row -> (0..TileSize.ACROSS - size.columns).map { Spot(it, row) } }
            .first { spot -> squares(spot).none { it in taken } }
            .also { taken += squares(it) }
    }
}

/** The nearest place in the list where the tile at [index] is really seen earlier or [later]. The one next to it may only fill a gap. */
fun nextPlace(sizes: List<TileSize>, index: Int, later: Boolean): Int? {
    fun position(spot: Spot) = spot.row * TileSize.ACROSS + spot.column
    val now = position(placeTiles(sizes)[index])
    val places = if (later) index + 1..sizes.lastIndex else index - 1 downTo 0
    return places.firstOrNull { place ->
        val then = position(placeTiles(sizes.toMutableList().apply { add(place, removeAt(index)) })[place])
        if (later) then > now else then < now
    }
}
