package io.github.alexdtt.elsewhere

import android.graphics.Rect
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.alexdtt.elsewhere.data.AppSource
import io.github.alexdtt.elsewhere.data.BackgroundSource
import io.github.alexdtt.elsewhere.data.BackupSource
import io.github.alexdtt.elsewhere.data.GroupsSource
import io.github.alexdtt.elsewhere.data.LayoutSource
import io.github.alexdtt.elsewhere.data.PauseSource
import io.github.alexdtt.elsewhere.data.RulesSource
import io.github.alexdtt.elsewhere.data.SetupSource
import io.github.alexdtt.elsewhere.model.Access
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.Choice
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.IDEA_LENGTH
import io.github.alexdtt.elsewhere.model.InstalledApps
import io.github.alexdtt.elsewhere.model.OpensToday
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.TileSize
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    /** Shown once, before the launcher is used for the first time. */
    data object Setup : Screen
    data object Search : Screen
    data object Settings : Screen
    data object Leave : Screen
    /** A looser choice, for a time range or for [app]. */
    data class Confirm(val choice: Choice, val app: AppEntry? = null) : Screen
    /** Replacing the rules with the ones from a file could make them looser. */
    data class Restore(val saved: SavedSetup) : Screen
    data class Wait(val app: AppEntry, val idea: String? = null) : Screen
}

/** Things only the activity can do. */
sealed interface Event {
    data class Open(val app: AppEntry, val from: Rect?) : Event
    data class OpenShortcut(val app: AppEntry, val shortcut: Shortcut, val from: Rect?) : Event
    data class Info(val app: AppEntry) : Event
    data class Uninstall(val app: AppEntry) : Event
    data object Notifications : Event
    data class Wallpaper(val picture: Uri) : Event
    data class Page(val address: String) : Event
    data object ChooseHome : Event
    data class Message(@StringRes val text: Int) : Event
}

/** Everything the screens show. */
data class LauncherState(
    val now: Long,
    /** Time that really passed. Undos count in this. */
    val realNow: Long = 0,
    val screen: Screen = Screen.Home,
    val installed: InstalledApps = InstalledApps(),
    val layout: HomeLayout = HomeLayout(),
    val rules: Rules = Rules(),
    val background: Background? = null,
    /** Things the user would rather do. Empty ones are not filled in. */
    val ideas: List<String> = emptyList(),
    val opens: OpensToday = OpensToday(),
    val groups: SearchGroups = SearchGroups(),
    /** Null once the setup is finished. */
    val setup: Setup? = null,
) {
    /** Apps that can be found in search right now. */
    val available get() = installed.all.filter { access(it) != Access.HIDDEN }

    /** Apps that may show on the home screen right now. */
    val placeable get() = available.filter(::canPlace)

    /** Apps whose group can be changed. An app and its copy at work share one rule, so the copy isn't listed again. */
    val adjustable get() = installed.all.filter { !it.isProtected }.let { apps ->
        val own = apps.filter { it.profile == null }.mapTo(HashSet()) { it.packageName }
        apps.filter { it.profile == null || it.packageName !in own }
    }

    /** Until the setup is finished, it takes the place of the home screen. */
    val home get() = if (setup == null) Screen.Home else Screen.Setup

    fun group(app: AppEntry) = if (app.isProtected) Group.NORMAL else rules.group(app.packageName, app.defaultGroup)

    fun access(app: AppEntry) = rules.access(group(app), minute)

    val minute get() = minuteOfDay(now)

    /** Browsers stay off the home screen. */
    fun canPlace(app: AppEntry) = group(app) != Group.BROWSER
}

/** Holds the launcher's state and decides what each action does. Knows nothing about how it looks. */
class LauncherViewModel(
    private val appSource: AppSource,
    private val layoutSource: LayoutSource,
    private val rulesSource: RulesSource,
    private val backgroundSource: BackgroundSource,
    private val pauseSource: PauseSource,
    private val setupSource: SetupSource,
    private val backupSource: BackupSource,
    private val groupsSource: GroupsSource,
    private val realTime: () -> Long,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mutableState = MutableStateFlow(LauncherState(
        now = clock(), realNow = realTime(), rules = rulesSource.load(), ideas = pauseSource.loadIdeas(), opens = pauseSource.loadOpens(),
        setup = setupSource.load(), groups = groupsSource.load(),
    ).run { copy(screen = home) })
    val state = mutableState.asStateFlow()

    private val eventChannel = Channel<Event>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private var loading: Job? = null
    private var ideasShown = 0
    private val stopObserving = appSource.observe(::loadApps)

    init {
        refreshTime()
        loadApps()
        loadBackground()
    }

    override fun onCleared() = stopObserving()

    /** Runs only while the launcher is on screen, so nothing happens in the background. */
    suspend fun keepTime() {
        while (true) {
            refreshTime()
            delay(60_000 - state.value.now % 60_000)
        }
    }

    /** Also forgets undos whose time is over. */
    fun refreshTime() {
        val now = clock()
        mutableState.update { it.copy(now = now, realNow = realTime()) }
        val settled = state.value.rules.settled(state.value.realNow)
        if (settled != state.value.rules) changeRules(settled)
        changeOpens(state.value.opens.on(dayOf(now)))
    }

    fun show(screen: Screen) = mutableState.update { it.copy(screen = screen) }

    fun showHome() = show(state.value.home)

    fun setupNext() = changeSetup { next(it) }

    fun setupBack() = changeSetup { back(it) }

    fun setupSelect(app: AppEntry, selected: Boolean) = changeSetup { select(app, selected) }

    fun setupGroup(app: AppEntry, group: Group) = changeSetup { with(app, group) }

    fun setupNight(hours: Hours) = changeSetup { copy(night = hours) }

    fun setupHides(atNight: Boolean) = changeSetup { copy(hidesAtNight = atNight) }

    /** The choices become the rules, and the setup never comes back. */
    fun finishSetup() {
        val setup = state.value.setup ?: return
        if (state.value.installed.all.isEmpty()) return // Still loading, so the chosen apps are not known yet.
        changeRules(setup.rules(state.value.adjustable))
        changeSetup { null }
        showHome()
    }

    private fun changeSetup(change: Setup.(List<AppEntry>) -> Setup?) {
        val changed = (state.value.setup ?: return).change(state.value.adjustable)
        mutableState.update { it.copy(setup = changed) }
        setupSource.save(changed)
    }

    fun open(app: AppEntry, from: Rect? = null) {
        refreshTime()
        when (state.value.access(app)) {
            Access.NORMAL -> send(Event.Open(app, from))
            Access.WAIT -> show(Screen.Wait(app, nextIdea()))
            Access.HIDDEN -> showHome()
        }
    }

    /** Distracting apps get none, or they would be a way around the wait. */
    suspend fun shortcuts(app: AppEntry): List<Shortcut> =
        if (state.value.group(app) == Group.NORMAL) withContext(io) { appSource.shortcuts(app) } else emptyList()

    fun openShortcut(app: AppEntry, shortcut: Shortcut, from: Rect?) =
        if (state.value.group(app) == Group.NORMAL) send(Event.OpenShortcut(app, shortcut, from)) else open(app, from)

    fun openInfo(app: AppEntry) = send(Event.Info(app))

    fun uninstall(app: AppEntry) = send(Event.Uninstall(app))

    fun openNotifications() = send(Event.Notifications)

    /** The wait is over. The app may have become hidden in the meantime. */
    fun openAfterWait(app: AppEntry) {
        refreshTime()
        showHome()
        if (state.value.access(app) == Access.HIDDEN) return
        changeOpens(state.value.opens.plusOne(app.packageName))
        send(Event.Open(app, from = null))
    }

    fun openClock() {
        state.value.installed.clock?.let { open(it) }
    }

    fun addToGrid(app: AppEntry) = changeLayout(R.string.home_full) { withInGrid(app.id, it) }

    fun addToDock(app: AppEntry) = changeLayout(R.string.dock_full) { withInDock(app.id, it) }

    fun remove(app: AppEntry) = changeLayout(R.string.home_full) { without(app.id) }

    /** Puts an app right [before] another one on the home screen, or last. */
    fun move(app: AppEntry, toDock: Boolean, before: String?) =
        changeLayout(if (toDock) R.string.dock_full else R.string.home_full) { moved(app.id, toDock, before, it) }

    fun setNight(hours: Hours) = choose { chooseNight(hours, it) }

    fun setWindow(hours: Hours) = choose { chooseWindow(hours, it) }

    fun setHasWindow(on: Boolean) = choose { chooseHasWindow(on, it) }

    fun setGroup(app: AppEntry, group: Group) = choose(app) { chooseGroup(app.packageName, app.defaultGroup, group, it) }

    /** Stricter choices apply at once, looser ones ask first. */
    private fun choose(app: AppEntry? = null, choice: Rules.(Long) -> Choice) {
        refreshTime()
        val current = state.value
        val chosen = current.rules.choice(current.realNow)
        if (chosen.isLooser) show(Screen.Confirm(chosen, app)) else changeRules(current.rules.with(chosen, current.realNow))
    }

    /** Nothing gets looser at night, also when night began while the question was on screen. */
    fun confirm(choice: Choice) {
        refreshTime()
        val current = state.value
        if (current.minute in current.rules.night) return
        changeRules(current.rules.with(choice, current.realNow))
        show(Screen.Settings)
    }

    fun undoChange(key: String) {
        refreshTime()
        changeRules(state.value.rules.undone(key, state.value.realNow))
    }

    fun setIdea(index: Int, text: String) {
        val ideas = state.value.ideas.mapIndexed { i, idea -> if (i == index) text.take(IDEA_LENGTH) else idea }
        mutableState.update { it.copy(ideas = ideas) }
        pauseSource.saveIdeas(ideas)
    }

    /** Only decides where the app is found in search. Its rule stays the same. */
    fun moveToGroup(app: AppEntry, category: Category) = changeGroups { with(app, category) }

    fun renameGroup(category: Category, name: String) = changeGroups { renamed(category, name) }

    fun resizeGroup(category: Category, size: TileSize) = changeGroups { resized(category, size) }

    fun setShowsNames(on: Boolean) = changeGroups { copy(showsNames = on) }

    fun setStartsTyping(on: Boolean) = changeGroups { copy(startsTyping = on) }

    private fun changeGroups(change: SearchGroups.() -> SearchGroups) {
        val groups = state.value.groups.change()
        mutableState.update { it.copy(groups = groups) }
        groupsSource.save(groups)
    }

    fun saveSetup(file: String) {
        val saved = state.value.run { SavedSetup(layout, rules, ideas, groups) }
        viewModelScope.launch {
            val worked = withContext(io) { backupSource.write(file, saved) }
            send(Event.Message(if (worked) R.string.setup_saved else R.string.cannot_save_file))
        }
    }

    /** On a new phone there is nothing to lose yet. Later on it asks first. */
    fun readSetup(file: String) {
        viewModelScope.launch {
            val saved = withContext(io) { backupSource.read(file) }
            when {
                saved == null -> send(Event.Message(R.string.cannot_use_file))
                state.value.setup == null -> show(Screen.Restore(saved))
                else -> {
                    replaceWith(saved)
                    changeSetup { null }
                    showHome()
                    send(Event.ChooseHome)
                }
            }
        }
    }

    fun restore(saved: SavedSetup) {
        refreshTime()
        if (state.value.minute in state.value.rules.night) return
        replaceWith(saved)
        showHome()
    }

    private fun replaceWith(saved: SavedSetup) {
        changeRules(saved.rules)
        changeGroups { saved.groups }
        mutableState.update { it.copy(layout = saved.layout, ideas = saved.ideas) }
        layoutSource.save(saved.layout)
        pauseSource.saveIdeas(saved.ideas)
    }

    /** Pages open in a browser, and those are hidden at night. */
    fun openPage(address: String) {
        refreshTime()
        val current = state.value
        send(if (current.minute in current.rules.night) Event.Message(R.string.night_title) else Event.Page(address))
    }

    fun choosePhoto(uri: Uri) {
        viewModelScope.launch {
            if (withContext(io) { backgroundSource.save(uri) }) loadBackground()
            else send(Event.Message(R.string.cannot_read_photo))
        }
    }

    fun useAsWallpaper() {
        viewModelScope.launch {
            val picture = withContext(io) { backgroundSource.shareable() }
            send(if (picture == null) Event.Message(R.string.cannot_set_wallpaper) else Event.Wallpaper(picture))
        }
    }

    fun removePhoto() {
        backgroundSource.clear()
        loadBackground()
    }

    private fun loadApps() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val installed = withContext(io) { appSource.load() }
            mutableState.update { it.copy(installed = installed, layout = layoutSource.load(installed.all)) }
        }
    }

    private fun loadBackground() {
        viewModelScope.launch {
            val background = withContext(io) { backgroundSource.load() }
            mutableState.update { it.copy(background = background) }
        }
    }

    /** Takes turns, so the wait doesn't always look the same. */
    private fun nextIdea(): String? {
        val ideas = state.value.ideas.map { it.trim() }.filter { it.isNotEmpty() }
        return if (ideas.isEmpty()) null else ideas[ideasShown++ % ideas.size]
    }

    private fun changeOpens(opens: OpensToday) {
        if (opens == state.value.opens) return
        mutableState.update { it.copy(opens = opens) }
        pauseSource.saveOpens(opens)
    }

    private fun changeRules(rules: Rules) {
        mutableState.update { it.copy(rules = rules) }
        rulesSource.save(rules)
    }

    private fun changeLayout(@StringRes fullMessage: Int, change: HomeLayout.(installed: Set<String>) -> HomeLayout?) {
        val current = state.value
        val placeable = current.installed.all.filter(current::canPlace).mapTo(HashSet()) { it.id }
        val layout = current.layout.change(placeable) ?: return send(Event.Message(fullMessage))
        mutableState.update { it.copy(layout = layout) }
        layoutSource.save(layout)
    }

    private fun send(event: Event) {
        eventChannel.trySend(event)
    }
}

private fun dayOf(time: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(time))

private fun minuteOfDay(time: Long): Int {
    val calendar = Calendar.getInstance().apply { timeInMillis = time }
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}
