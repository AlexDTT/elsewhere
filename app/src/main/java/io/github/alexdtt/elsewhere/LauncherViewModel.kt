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
import io.github.alexdtt.elsewhere.data.WidgetSource
import io.github.alexdtt.elsewhere.model.Access
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.Choice
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget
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
import io.github.alexdtt.elsewhere.model.WidgetKind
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
    /** Choosing a widget for the home screen, or for search. */
    data class Widgets(val forSearch: Boolean = false) : Screen
    data class Clock(val fromSettings: Boolean = false) : Screen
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
    /** Android asks whether the launcher may show it. */
    data class AskForWidget(val widget: HomeWidget) : Event
    data class SetUpWidget(val widget: HomeWidget) : Event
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
    val widgetKinds: List<WidgetKind> = emptyList(),
    /** Numbers of the widgets that Android fills. The others have to be added again. */
    val readyWidgets: Set<Int> = emptySet(),
    /** Null once the setup is finished. */
    val setup: Setup? = null,
) {
    /** Apps that can be found in search right now. */
    val available get() = installed.all.filter { access(it) != Access.HIDDEN }

    /** Apps that may show on the home screen right now. */
    val placeable get() = available.filter(::canPlace)

    /**
     * Widgets come only from apps that are always available. A tap on one opens its app at once, so any other app
     * would have a way around its pause.
     */
    val allowedKinds get() = installed.all.filter { it.profile == null && group(it) == Group.NORMAL }
        .mapTo(HashSet()) { it.packageName }.let { allowed -> widgetKinds.filter { it.packageName in allowed } }

    /** The ones on the home screen and in search, also when they are hidden. */
    val allWidgets get() = layout.widgets + groups.widgets

    /** The widgets that show right now, by their ID, with their names. */
    val widgets: Map<String, String> get() {
        val names = allowedKinds.associate { it.provider to it.label }
        return allWidgets.mapNotNull { widget -> names[widget.provider]?.let { widget.id to it } }.toMap()
    }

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

/** A widget that Android or its app still asks about, and the one whose place it takes. */
private data class Coming(val widget: HomeWidget, val replaces: HomeWidget?, val forSearch: Boolean)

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
    private val widgetSource: WidgetSource,
    private val realTime: () -> Long,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mutableState = MutableStateFlow(LauncherState(
        now = clock(), realNow = realTime(), rules = rulesSource.load(), ideas = pauseSource.loadIdeas(), opens = pauseSource.loadOpens(),
        setup = setupSource.load(), groups = groupsSource.load(), layout = HomeLayout(look = layoutSource.loadLook()),
    ).run { copy(screen = home) })
    val state = mutableState.asStateFlow()

    private val eventChannel = Channel<Event>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private var loading: Job? = null
    private var ideasShown = 0

    private var coming: Coming? = null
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

    /** Without room it says so before Android asks anything. */
    fun addWidget(kind: WidgetKind, size: TileSize) {
        val plan = HomeWidget(0, size, kind.provider)
        val forSearch = (state.value.screen as? Screen.Widgets)?.forSearch == true
        if (!forSearch && changed { withInGrid(plan.id, it) } == null) return send(Event.Message(noRoomFor(size)))
        fetch(plan, replaces = null, forSearch)
    }

    /** After restoring a file on another phone, Android has to be asked again. */
    fun addWidgetAgain(widget: HomeWidget) = fetch(widget, replaces = widget, forSearch = widget in state.value.groups.widgets)

    private fun fetch(plan: HomeWidget, replaces: HomeWidget?, forSearch: Boolean) {
        dropComing()
        // A restored file can hold numbers of another phone, so those are skipped.
        val taken = state.value.allWidgets.map { it.number }
        val widget = plan.copy(number = generateSequence(widgetSource::allocate).first { it !in taken })
        coming = Coming(widget, replaces, forSearch)
        if (widgetSource.bind(widget)) widgetAllowed(true) else send(Event.AskForWidget(widget))
    }

    fun widgetAllowed(allowed: Boolean) {
        val widget = coming?.widget ?: return
        if (!allowed || !widgetSource.isReady(widget)) return dropComing()
        if (widgetSource.needsSetup(widget)) send(Event.SetUpWidget(widget)) else widgetSetUp(true)
    }

    fun widgetSetUp(done: Boolean) {
        val (widget, old, forSearch) = coming ?: return
        if (!done) return dropComing()
        coming = null
        mutableState.update { it.copy(readyWidgets = it.readyWidgets + widget.number) }
        if (forSearch) {
            changeGroups { if (old == null) withWidget(widget) else replaced(old, widget) }
            return show(Screen.Search)
        }
        val placed = changeLayout(R.string.widget_full) { if (old == null) withInGrid(widget.id, it) else replaced(old.id, widget.id, it) }
        if (placed) showHome() else widgetSource.delete(widget.number)
    }

    private fun dropComing() {
        coming?.let { widgetSource.delete(it.widget.number) }
        coming = null
    }

    fun resizeWidget(widget: HomeWidget, size: TileSize) {
        val resized = widget.copy(size = size)
        if (widget in state.value.groups.widgets) changeGroups { replaced(widget, resized) }
        else changeLayout(noRoomFor(size)) { replaced(widget.id, resized.id, it) }
    }

    private fun noRoomFor(size: TileSize) =
        if (size == TileSize.TALL && state.value.layout.look.splitsGrid) R.string.clock_and_tall else R.string.widget_full

    /** The clock's place and style, and whether apps show their names. */
    fun changeLook(change: HomeLook.() -> HomeLook) {
        changeLayout(R.string.clock_and_tall) { withLook(look.change(), it) }
    }

    fun moveWidget(widget: HomeWidget, before: String?) =
        changeLayout(R.string.home_full) { moved(widget.id, toDock = false, before, it) }

    fun removeWidget(widget: HomeWidget) {
        if (widget in state.value.groups.widgets) changeGroups { without(widget) }
        else changeLayout(R.string.home_full) { without(widget.id) }
    }

    /** Puts a group or widget in search right [before] another one, or last. */
    fun moveInSearch(id: String, before: String?) = changeGroups { placed(id, before) }

    suspend fun widgetPreview(kind: WidgetKind) = withContext(io) { widgetSource.preview(kind) }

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
        val before = state.value
        val groups = before.groups.change()
        mutableState.update { it.copy(groups = groups) }
        groupsSource.save(groups)
        giveBack(before)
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
        mutableState.update { it.copy(ideas = saved.ideas) }
        setLayout(saved.layout)
        pauseSource.saveIdeas(saved.ideas)
        loadApps() // Finds out which of the widgets Android still fills.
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
            val kinds = withContext(io) { widgetSource.load() }
            val layout = layoutSource.load(installed.all)
            val all = layout.widgets + state.value.groups.widgets
            val ready = all.filter(widgetSource::isReady).mapTo(HashSet()) { it.number }
            mutableState.update { it.copy(installed = installed, layout = layout, widgetKinds = kinds, readyWidgets = ready) }
            // Left behind if the launcher was closed while a widget was being added.
            (widgetSource.numbers() - all.map { it.number }.toSet() - setOfNotNull(coming?.widget?.number)).forEach(widgetSource::delete)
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

    /** Returns false when there was no room. */
    private fun changeLayout(@StringRes fullMessage: Int, change: HomeLayout.(installed: Set<String>) -> HomeLayout?): Boolean {
        val layout = changed(change)
        if (layout == null) send(Event.Message(fullMessage)) else setLayout(layout)
        return layout != null
    }

    /** A widget hidden by its app's rule keeps its place, unless something else needs it. */
    private fun changed(change: HomeLayout.(installed: Set<String>) -> HomeLayout?): HomeLayout? {
        val current = state.value
        val apps = current.installed.all.filter(current::canPlace).mapTo(HashSet()) { it.id }
        val providers = current.widgetKinds.mapTo(HashSet()) { it.provider }
        val all = current.layout.widgets.filter { it.provider in providers }.map { it.id }
        return current.layout.change(apps + all) ?: current.layout.change(apps + current.widgets.keys)
    }

    private fun setLayout(layout: HomeLayout) {
        val before = state.value
        mutableState.update { it.copy(layout = layout) }
        layoutSource.save(layout)
        giveBack(before)
    }

    /** Lets Android forget the widgets that are gone since [before]. */
    private fun giveBack(before: LauncherState) =
        (before.allWidgets.map { it.number } - state.value.allWidgets.map { it.number }.toSet()).forEach(widgetSource::delete)

    private fun send(event: Event) {
        eventChannel.trySend(event)
    }
}

private fun dayOf(time: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(time))

private fun minuteOfDay(time: Long): Int {
    val calendar = Calendar.getInstance().apply { timeInMillis = time }
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}
