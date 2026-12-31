package io.github.alexdtt.elsewhere.model

/** A widget on the home screen or among the search groups. Android knows it by its [number], and [provider] is the part of an app that fills it. */
data class HomeWidget(val number: Int, val size: TileSize, val provider: String) {
    /** Holds everything about it, so it can sit among apps or groups and is saved like them. */
    val id get() = "$MARK$number:${size.name}:$provider"

    val packageName get() = provider.substringBefore('/')

    /** One square is as large as two by two icons. */
    val columns get() = size.columns * 2
    val rows get() = size.rows * 2

    companion object {
        private const val MARK = "widget:"

        /** A large one would leave no room for anything else. */
        val SIZES = listOf(TileSize.SMALL, TileSize.WIDE, TileSize.TALL)

        /** Null for apps, and for anything that doesn't make sense. */
        fun parse(id: String): HomeWidget? {
            if (!id.startsWith(MARK)) return null
            val parts = id.removePrefix(MARK).split(":", limit = 3)
            val number = parts[0].toIntOrNull() ?: return null
            val size = SIZES.find { it.name == parts.getOrNull(1) } ?: return null
            return HomeWidget(number, size, parts.getOrNull(2)?.takeIf { '/' in it } ?: return null)
        }
    }
}

/** A widget that an installed app offers. */
data class WidgetKind(val provider: String, val label: String, val suggested: TileSize) {
    val packageName get() = provider.substringBefore('/')
}
