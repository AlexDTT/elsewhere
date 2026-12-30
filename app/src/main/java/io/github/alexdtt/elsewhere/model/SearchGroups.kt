package io.github.alexdtt.elsewhere.model

/** What someone changed about the groups on the search screen: apps [moved] by package name, and [names] of their own. */
data class SearchGroups(val moved: Map<String, Category> = emptyMap(), val names: Map<Category, String> = emptyMap()) {
    fun of(app: AppEntry) = moved[app.packageName] ?: app.category

    /** Moving an app back to where it was forgets the change. */
    fun with(app: AppEntry, category: Category) =
        copy(moved = if (category == app.category) moved - app.packageName else moved + (app.packageName to category))

    /** Without a name, the group gets its own one back. */
    fun renamed(category: Category, name: String): SearchGroups {
        val clean = name.replace('\n', ' ').trim().take(NAME_LENGTH).trim()
        return copy(names = if (clean.isEmpty()) names - category else names + (category to clean))
    }

    /** As plain texts, the way they are stored. */
    fun toTexts() = moved.entries.associate { (name, category) -> APP + name to category.name } +
        names.entries.associate { (category, name) -> NAME + category.name to name }

    companion object {
        const val NAME_LENGTH = 24
        private const val APP = "app:"
        private const val NAME = "name:"

        /** Leaves out what it doesn't know, for example from a newer version. */
        fun from(texts: Map<String, String>): SearchGroups {
            fun category(name: String) = Category.entries.find { it.name == name }
            val moved = texts.filterKeys { it.startsWith(APP) }
                .mapNotNull { (key, name) -> category(name)?.let { key.removePrefix(APP) to it } }.toMap()
            return texts.filterKeys { it.startsWith(NAME) }.entries.fold(SearchGroups(moved)) { groups, (key, name) ->
                category(key.removePrefix(NAME))?.let { groups.renamed(it, name) } ?: groups
            }
        }
    }
}
