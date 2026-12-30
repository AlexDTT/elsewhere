package io.github.alexdtt.elsewhere.model

/** What a saved file holds: everything someone chose, apart from the background photo. */
data class SavedSetup(
    val layout: HomeLayout,
    val rules: Rules,
    val ideas: List<String>,
    val groups: SearchGroups = SearchGroups(),
) {
    /** Files can be edited by hand, so nothing in them is taken for granted. */
    fun checked() = SavedSetup(
        layout.dock.distinct().take(HomeLayout.COLUMNS).let { dock ->
            HomeLayout(dock, layout.grid.distinct().minus(dock.toSet()).take(HomeLayout.GRID_SIZE))
        },
        Rules(rules.values.filterKeys(Rules::isKnown)),
        List(IDEA_COUNT) { ideas.getOrNull(it).orEmpty().replace('\n', ' ').take(IDEA_LENGTH) },
        groups,
    )
}
