package io.github.alexdtt.elsewhere.model

/** The screens shown once, the first time the launcher opens. */
enum class SetupStep { WELCOME, APPS, NIGHT, IDEAS, TRY, HOME }

/** How sure the setup is about an app. Only the ones in the middle need a decision. */
enum class Guess { DISTRACTING, UNSURE, CALM }

/** What was chosen in the setup so far. No rule applies before it is finished. */
data class Setup(
    val step: SetupStep = SetupStep.WELCOME,
    /** Groups chosen by hand, by package name. The other apps follow the suggestions. */
    val changed: Map<String, Group> = emptyMap(),
    val night: Hours = Rules().night,
    val hidesAtNight: Boolean = true,
) {
    fun group(app: AppEntry) = changed[app.packageName] ?: suggested(app)

    fun isSelected(app: AppEntry) = group(app) != Group.NORMAL

    fun with(app: AppEntry, group: Group) = copy(changed = changed + (app.packageName to group))

    /** A selected app starts with the suggested group, or else as a distracting one. */
    fun select(app: AppEntry, selected: Boolean) = with(
        app, if (!selected) Group.NORMAL else suggested(app).takeIf { it != Group.NORMAL } ?: Group.MESSAGING,
    )

    /** Without distracting apps there is nothing to hide or to wait for. An empty list only means it is still loading. */
    fun steps(apps: List<AppEntry>) =
        if (apps.isEmpty() || apps.any(::isSelected)) SetupStep.entries else listOf(SetupStep.WELCOME, SetupStep.APPS, SetupStep.HOME)

    fun next(apps: List<AppEntry>) = steps(apps).firstOrNull { it > step }?.let { copy(step = it) } ?: this

    fun back(apps: List<AppEntry>) = steps(apps).lastOrNull { it < step }?.let { copy(step = it) } ?: this

    /** The rules to start with. Only what differs from the suggestions is written down. */
    fun rules(apps: List<AppEntry>): Rules {
        val hours = if (hidesAtNight) night else Hours(night.start, night.start)
        val groups = apps.filter { group(it) != suggested(it) }.associate { Rules.appKey(it.packageName) to group(it).name }
        return Rules(suggestions.values + groups + mapOf(
            Rules.NIGHT to hours.toString(),
            Rules.WINDOW_SWITCH to Rules.OFF, // It can be turned on in the settings.
        ))
    }

    companion object {
        private val suggestions = Rules(mapOf(Rules.SETUP to Rules.LONG_LIST))

        private fun suggested(app: AppEntry) = suggestions.group(app.packageName, app.defaultGroup)

        fun guess(app: AppEntry) = when {
            suggested(app) != Group.NORMAL -> Guess.DISTRACTING
            app.isCalm -> Guess.CALM
            else -> Guess.UNSURE
        }
    }
}
