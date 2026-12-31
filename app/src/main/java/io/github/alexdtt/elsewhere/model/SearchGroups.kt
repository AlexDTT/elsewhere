package io.github.alexdtt.elsewhere.model

/** What someone changed about the search screen: apps [moved] by package name, [names] of their own, [sizes] and widgets. */
data class SearchGroups(
    val moved: Map<String, Category> = emptyMap(),
    val names: Map<Category, String> = emptyMap(),
    val sizes: Map<Category, TileSize> = emptyMap(),
    val showsNames: Boolean = true,
    /** Search opens with the keyboard on screen. */
    val startsTyping: Boolean = false,
    /** Names of categories and IDs of widgets. Empty until something is moved or added. */
    val order: List<String> = emptyList(),
) {
    val widgets get() = order.mapNotNull(HomeWidget::parse)

    /** Everything in its place, also the categories nobody has moved. */
    private val places get() = order + Category.entries.map { it.name }.filter { it !in order }

    /** What to show, in order. */
    fun tiles(shown: Set<String>) = places.filter { it in shown }

    /** New widgets come first, where they are seen right away. */
    fun withWidget(widget: HomeWidget) = copy(order = listOf(widget.id) + places)

    fun without(widget: HomeWidget) = copy(order = order - widget.id)

    fun replaced(old: HomeWidget, new: HomeWidget) = copy(order = order.map { if (it == old.id) new.id else it })

    /** Puts a group or widget right [before] another one, or last. */
    fun placed(id: String, before: String?): SearchGroups {
        val rest = places - id
        val place = rest.indexOf(before).takeIf { it >= 0 } ?: rest.size
        return copy(order = rest.take(place) + id + rest.drop(place))
    }

    fun of(app: AppEntry) = moved[app.packageName] ?: app.category

    /** Moving an app back to where it was forgets the change. */
    fun with(app: AppEntry, category: Category) =
        copy(moved = if (category == app.category) moved - app.packageName else moved + (app.packageName to category))

    /** Without a name, the group gets its own one back. */
    fun renamed(category: Category, name: String): SearchGroups {
        val clean = name.replace('\n', ' ').trim().take(NAME_LENGTH).trim()
        return copy(names = if (clean.isEmpty()) names - category else names + (category to clean))
    }

    fun size(category: Category) = sizes[category] ?: TileSize.SMALL

    fun resized(category: Category, size: TileSize) =
        copy(sizes = if (size == TileSize.SMALL) sizes - category else sizes + (category to size))

    /** As plain texts, the way they are stored. */
    fun toTexts() = moved.entries.associate { (name, category) -> APP + name to category.name } +
        names.entries.associate { (category, name) -> NAME + category.name to name } +
        sizes.entries.associate { (category, size) -> SIZE + category.name to size.name } +
        listOfNotNull((HIDES_NAMES to YES).takeIf { !showsNames }, (STARTS_TYPING to YES).takeIf { startsTyping }, (ORDER to order.joinToString("\n")).takeIf { order.isNotEmpty() })

    companion object {
        const val NAME_LENGTH = 24
        private const val APP = "app:"
        private const val NAME = "name:"
        private const val SIZE = "size:"
        private const val HIDES_NAMES = "hides names"
        private const val STARTS_TYPING = "starts typing"
        private const val ORDER = "order"
        private const val YES = "yes"

        /** Leaves out what it doesn't know, for example from a newer version. */
        fun from(texts: Map<String, String>): SearchGroups {
            fun category(name: String) = Category.entries.find { it.name == name }
            val moved = texts.filterKeys { it.startsWith(APP) }
                .mapNotNull { (key, name) -> category(name)?.let { key.removePrefix(APP) to it } }.toMap()
            val sizes = texts.filterKeys { it.startsWith(SIZE) }.mapNotNull { (key, name) ->
                val size = TileSize.entries.find { it.name == name } ?: return@mapNotNull null
                category(key.removePrefix(SIZE))?.let { it to size }
            }.toMap()
            val order = texts[ORDER].orEmpty().lines().filter { category(it) != null || HomeWidget.parse(it) != null }
                .distinctBy { HomeWidget.parse(it)?.number ?: it }
            val start = SearchGroups(
                moved, sizes = sizes, showsNames = texts[HIDES_NAMES] != YES, startsTyping = texts[STARTS_TYPING] == YES, order = order,
            )
            return texts.filterKeys { it.startsWith(NAME) }.entries.fold(start) { groups, (key, name) ->
                category(key.removePrefix(NAME))?.let { groups.renamed(it, name) } ?: groups
            }
        }
    }
}
