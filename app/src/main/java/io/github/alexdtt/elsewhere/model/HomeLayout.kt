package io.github.alexdtt.elsewhere.model

import kotlin.math.abs

/**
 * What sits in the dock and grid, in order. Apps are identified by their flattened component name, and the grid
 * can also hold the ID of a [HomeWidget]. The [look] belongs here because a clock in the middle leaves less room.
 */
data class HomeLayout(
    val dock: List<String> = emptyList(),
    val grid: List<String> = emptyList(),
    val look: HomeLook = HomeLook(),
) {
    val widgets get() = grid.mapNotNull(HomeWidget::parse)

    operator fun contains(id: String) = id in dock || id in grid

    fun without(id: String) = copy(dock = dock - id, grid = grid - id)

    /** Returns null when full. Whatever is no longer [installed] gives up its place. */
    fun withInGrid(id: String, installed: Set<String>) = moved(id, toDock = false, before = null, installed)

    fun withInDock(id: String, installed: Set<String>) = moved(id, toDock = true, before = null, installed)

    /** Puts something right [before] something else, or last. Returns null when there is no room. */
    fun moved(id: String, toDock: Boolean, before: String?, installed: Set<String>): HomeLayout? {
        val rest = without(id)
        val present = (if (toDock) rest.dock else rest.grid).filter { it in installed }
        val place = present.indexOf(before).takeIf { it >= 0 } ?: present.size
        val placed = present.take(place) + id + present.drop(place)
        if (if (toDock) placed.size > COLUMNS else arrange(placed, look.splitsGrid) == null) return null
        return if (toDock) rest.copy(dock = placed) else rest.copy(grid = placed)
    }

    /** Puts [new] where [old] was, for example the same widget in another size. */
    fun replaced(old: String, new: String, installed: Set<String>): HomeLayout? {
        val present = grid.filter { it in installed || it == old }.map { if (it == old) new else it }
        return if (new !in present || arrange(present, look.splitsGrid) == null) null else copy(grid = present)
    }

    /** Returns null when the clock would have to stand in the middle of a tall widget. */
    fun withLook(look: HomeLook, installed: Set<String>): HomeLayout? {
        if (!look.splitsGrid || this.look.splitsGrid) return copy(look = look)
        val present = grid.filter { it in installed }
        return if (arrange(present, split = true) == null) null else copy(grid = present, look = look)
    }

    companion object {
        const val COLUMNS = 4
        const val ROWS = 4

        /** The rows above a clock in the middle. */
        const val HALF = ROWS / 2
        const val GRID_SIZE = COLUMNS * ROWS

        /** Leaves out what there is no room for. */
        fun fitting(grid: List<String>, split: Boolean) =
            grid.fold(emptyList<String>()) { placed, id -> if (arrange(placed + id, split) == null) placed else placed + id }

        /**
         * The cell where each thing on the grid starts, counted from the top left. Widgets go as near as possible to
         * their place in the order, on the left or right half, and the apps flow around them. Nothing covers both
         * the second and third row when they are [split] by the clock. Null without enough room.
         */
        fun arrange(grid: List<String>, split: Boolean): List<Int>? {
            val widgets = grid.map(HomeWidget::parse)
            val free = BooleanArray(GRID_SIZE) { true }
            val starts = IntArray(grid.size)

            fun place(from: Int, appsBefore: Int): Boolean {
                val next = (from until grid.size).firstOrNull { widgets[it] != null }
                    ?: return free.count { it } >= widgets.count { it == null }
                val widget = widgets[next]!!
                val before = appsBefore + next - from
                val wanted = free.indices.filter { free[it] }.getOrElse(before) { GRID_SIZE }
                val open = widget.starts(split).filter { start -> widget.cells(start).all { free[it] } }
                for (start in open.sortedWith(compareBy({ abs(it - wanted) }, { -it }))) {
                    widget.cells(start).forEach { free[it] = false }
                    starts[next] = start
                    if (place(next + 1, before)) return true
                    widget.cells(start).forEach { free[it] = true }
                }
                return false
            }

            if (!place(0, 0)) return null
            val left = free.indices.filter { free[it] }.iterator()
            grid.indices.forEach { if (widgets[it] == null) starts[it] = left.next() }
            return starts.toList()
        }

        /** What covers a cell, or else what comes after it. */
        fun at(grid: List<String>, row: Int, column: Int, split: Boolean): String? {
            val starts = arrange(grid, split) ?: return null
            val cell = row * COLUMNS + column
            val covering = grid.indices.find { index ->
                HomeWidget.parse(grid[index])?.let { cell in it.cells(starts[index]) } ?: (starts[index] == cell)
            }
            return grid.getOrNull(covering ?: grid.indices.filter { starts[it] > cell }.minByOrNull { starts[it] } ?: return null)
        }

        private fun HomeWidget.starts(split: Boolean) =
            (0..ROWS - rows).filter { !split || it / HALF == (it + rows - 1) / HALF }.flatMap { row -> (0..COLUMNS - columns step 2).map { row * COLUMNS + it } }

        private fun HomeWidget.cells(start: Int) =
            (0 until rows).flatMap { row -> (0 until columns).map { start + row * COLUMNS + it } }
    }
}
