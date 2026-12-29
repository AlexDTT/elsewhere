package io.github.alexdtt.elsewhere.model

/** Which apps sit in the dock and grid, in order. Apps are identified by their flattened component name. */
data class HomeLayout(val dock: List<String> = emptyList(), val grid: List<String> = emptyList()) {
    operator fun contains(id: String) = id in dock || id in grid

    fun without(id: String) = HomeLayout(dock - id, grid - id)

    /** Returns null when full. Apps that are no longer [installed] give up their place. */
    fun withInGrid(id: String, installed: Set<String>): HomeLayout? {
        val rest = without(id)
        val present = rest.grid.filter { it in installed }
        return if (present.size >= GRID_SIZE) null else rest.copy(grid = present + id)
    }

    fun withInDock(id: String, installed: Set<String>): HomeLayout? {
        val rest = without(id)
        val present = rest.dock.filter { it in installed }
        return if (present.size >= COLUMNS) null else rest.copy(dock = present + id)
    }

    /** Puts an app right [before] another one, or last. Returns null when there is no room. */
    fun moved(id: String, toDock: Boolean, before: String?, installed: Set<String>): HomeLayout? {
        val rest = without(id)
        val present = (if (toDock) rest.dock else rest.grid).filter { it in installed }
        if (present.size >= if (toDock) COLUMNS else GRID_SIZE) return null
        val place = present.indexOf(before).takeIf { it >= 0 } ?: present.size
        val placed = present.take(place) + id + present.drop(place)
        return if (toDock) rest.copy(dock = placed) else rest.copy(grid = placed)
    }

    companion object {
        const val COLUMNS = 4
        const val GRID_SIZE = COLUMNS * 4
    }
}
