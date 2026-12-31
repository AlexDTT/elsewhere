package io.github.alexdtt.elsewhere

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import io.github.alexdtt.elsewhere.data.AppSource
import io.github.alexdtt.elsewhere.data.BackgroundSource
import io.github.alexdtt.elsewhere.data.BackupSource
import io.github.alexdtt.elsewhere.data.GroupsSource
import io.github.alexdtt.elsewhere.data.LayoutSource
import io.github.alexdtt.elsewhere.data.PauseSource
import io.github.alexdtt.elsewhere.data.RulesSource
import io.github.alexdtt.elsewhere.data.SetupSource
import io.github.alexdtt.elsewhere.data.WidgetSource
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.ClockSide
import io.github.alexdtt.elsewhere.model.ClockSize
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.InstalledApps
import io.github.alexdtt.elsewhere.model.OpensToday
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.SetupStep
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.WidgetKind
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the launcher decides, with made-up apps and a clock the test controls. */
@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private var now = time(12)
    private var real = 0L
    private var savedRules = Rules()
    private var savedLayout = HomeLayout()
    private var savedIdeas = listOf("", "", "")
    private var savedOpens = OpensToday()
    private var savedSetup: Setup? = null
    private var savedFile: SavedSetup? = null
    private var savedGroups = SearchGroups()
    private val newNote = Shortcut("new", "New", null)
    private var appsChanged = {}
    private val events = mutableListOf<Event>()

    /** Android's side of the widgets: which numbers are in use, and the provider each one shows. */
    private val bound = mutableMapOf<Int, String?>()
    private var asks = true
    private var hasSetup = false
    private val noteList = WidgetKind("test.Notes/List", "Notes list", TileSize.SMALL)
    private val chats = WidgetKind("test.Chat/List", "Chats", TileSize.SMALL)

    private val notes = app("Notes", Group.NORMAL)
    private val chat = app("Chat", Group.MESSAGING)
    private val feed = app("Feed", Group.SCROLLING)
    private val browser = app("Browser", Group.BROWSER)
    private val clock = app("Clock", Group.NORMAL)
    private val phone = app("Phone", Group.SCROLLING, isProtected = true)
    private var installed = InstalledApps(listOf(notes, chat, feed, browser, clock, phone), clock = clock)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun time(hour: Int, minute: Int = 0) =
        Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 1, hour, minute, 0) }.timeInMillis

    private fun app(label: String, group: Group, isProtected: Boolean = false) =
        AppEntry(label, "test.$label", "Main", NoImage, group, isProtected)

    private fun start() = LauncherViewModel(
        object : AppSource {
            override fun load() = installed
            override fun shortcuts(app: AppEntry) = listOf(newNote)
            override fun observe(onChange: () -> Unit): () -> Unit { appsChanged = onChange; return {} }
        },
        object : LayoutSource {
            override fun load(apps: List<AppEntry>) = savedLayout
            override fun loadLook() = savedLayout.look
            override fun save(layout: HomeLayout) { savedLayout = layout }
        },
        object : RulesSource {
            override fun load() = savedRules
            override fun save(rules: Rules) { savedRules = rules }
        },
        object : BackgroundSource {
            override fun load() = Background(NoImage, NoImage, isCustom = false)
            override fun save(uri: Uri) = false
            override fun clear() = Unit
            override fun shareable() = null
        },
        object : PauseSource {
            override fun loadIdeas() = savedIdeas
            override fun saveIdeas(ideas: List<String>) { savedIdeas = ideas }
            override fun loadOpens() = savedOpens
            override fun saveOpens(opens: OpensToday) { savedOpens = opens }
        },
        object : SetupSource {
            override fun load() = savedSetup
            override fun save(setup: Setup?) { savedSetup = setup }
        },
        object : BackupSource {
            override fun write(file: String, saved: SavedSetup): Boolean { savedFile = saved; return true }
            override fun read(file: String) = savedFile
        },
        object : GroupsSource {
            override fun load() = savedGroups
            override fun save(groups: SearchGroups) { savedGroups = groups }
        },
        object : WidgetSource {
            override fun load() = listOf(noteList, chats)
            override fun preview(kind: WidgetKind) = null
            override fun allocate() = ((bound.keys.maxOrNull() ?: 0) + 1).also { bound[it] = null }
            override fun bind(widget: HomeWidget) = !asks.also { if (!it) bound[widget.number] = widget.provider }
            override fun isReady(widget: HomeWidget) = bound[widget.number] == widget.provider
            override fun needsSetup(widget: HomeWidget) = hasSetup
            override fun numbers() = bound.keys.toList()
            override fun delete(number: Int) { bound -= number }
        },
        realTime = { real }, clock = { now }, io = dispatcher,
    ).also { viewModel -> CoroutineScope(dispatcher).launch { viewModel.events.collect { events += it } } }

    private fun LauncherViewModel.labels() = state.value.available.map { it.label }

    private val looser = SavedSetup(HomeLayout(listOf(notes.id)), Rules(mapOf(Rules.NIGHT to "0-0")), listOf("Read", "", ""))

    @Test fun `an app stays in the group it was moved to and keeps its rule`() {
        val launcher = start()
        launcher.moveToGroup(chat, Category.WORK)
        launcher.renameGroup(Category.WORK, "  Uni  ")
        launcher.saveSetup("file")
        appsChanged()
        assertEquals(Category.WORK, start().state.value.groups.of(chat))
        assertEquals(Group.MESSAGING, launcher.state.value.group(chat))
        assertEquals("Uni", savedFile?.groups?.names?.get(Category.WORK))
        launcher.renameGroup(Category.WORK, " ")
        launcher.moveToGroup(chat, chat.category)
        assertEquals(SearchGroups(), savedGroups)
        launcher.restore(savedFile!!)
        assertEquals(savedFile?.groups, savedGroups)
    }

    @Test fun `stored groups survive and unknown ones are left out`() {
        val groups = SearchGroups(
            mapOf("a.b" to Category.MONEY), mapOf(Category.PLAY to "Fun"), mapOf(Category.WORK to TileSize.WIDE), showsNames = false, startsTyping = true,
        )
        val unknown = mapOf("app:c" to "GONE", "name:GONE" to "x", "size:GONE" to "WIDE", "size:PLAY" to "HUGE", "y" to "z")
        assertEquals(groups, SearchGroups.from(groups.toTexts() + unknown))
        assertEquals(SearchGroups(), SearchGroups.from(emptyMap()))
    }

    @Test fun `search choices are kept and can be taken back`() {
        val launcher = start()
        launcher.resizeGroup(Category.WORK, TileSize.LARGE)
        launcher.setShowsNames(false)
        launcher.setStartsTyping(true)
        val kept = start().state.value.groups
        assertEquals(TileSize.LARGE, kept.size(Category.WORK))
        assertEquals(TileSize.SMALL, kept.size(Category.MONEY))
        assertEquals(listOf(false, true), listOf(kept.showsNames, kept.startsTyping))
        launcher.resizeGroup(Category.WORK, TileSize.SMALL)
        launcher.setShowsNames(true)
        launcher.setStartsTyping(false)
        assertEquals(SearchGroups(), savedGroups)
    }

    private fun LauncherViewModel.answer(allowed: Boolean) {
        val asked = (this@LauncherViewModelTest.events.last() as Event.AskForWidget).widget
        if (allowed) bound[asked.number] = asked.provider
        widgetAllowed(allowed)
    }

    @Test fun `a widget is added once Android and its app are satisfied`() {
        hasSetup = true
        val launcher = start()
        launcher.show(Screen.Widgets())
        launcher.addWidget(noteList, TileSize.WIDE)
        assertEquals(emptyList<HomeWidget>(), savedLayout.widgets)
        launcher.answer(true)
        assertTrue(events.last() is Event.SetUpWidget)
        assertEquals(emptyList<HomeWidget>(), savedLayout.widgets)
        launcher.widgetSetUp(true)
        assertEquals(listOf(HomeWidget(1, TileSize.WIDE, noteList.provider)), savedLayout.widgets)
        assertEquals(setOf(1), launcher.state.value.readyWidgets)
        assertEquals(listOf("Notes list"), launcher.state.value.widgets.values.toList())
        assertEquals(Screen.Home, launcher.state.value.screen)
    }

    @Test fun `a refused widget leaves nothing behind`() {
        hasSetup = true
        val launcher = start()
        launcher.addWidget(noteList, TileSize.SMALL)
        launcher.answer(false)
        launcher.addWidget(noteList, TileSize.SMALL)
        launcher.answer(true)
        launcher.widgetSetUp(false)
        launcher.widgetSetUp(true) // An answer that comes twice.
        assertEquals(emptyMap<Int, String?>(), bound)
        assertEquals(HomeLayout(), savedLayout)
    }

    @Test fun `without room Android isn't even asked`() {
        savedLayout = HomeLayout(grid = List(2) { HomeWidget(it + 1, TileSize.WIDE, noteList.provider).id })
        savedLayout.widgets.forEach { bound[it.number] = it.provider }
        val launcher = start()
        launcher.addWidget(noteList, TileSize.SMALL)
        assertEquals(listOf<Event>(Event.Message(R.string.widget_full)), events)
        assertEquals(setOf(1, 2), bound.keys)
    }

    @Test fun `only always available apps have widgets`() {
        asks = false
        val launcher = start()
        assertEquals(listOf(noteList), launcher.state.value.allowedKinds)
        launcher.addWidget(noteList, TileSize.SMALL)
        assertEquals(1, launcher.state.value.widgets.size)
        for (group in listOf(Group.SHORT_WAIT, Group.MESSAGING, Group.SCROLLING, Group.BROWSER)) {
            launcher.setGroup(notes, group)
            if (launcher.state.value.screen is Screen.Confirm) launcher.confirm((launcher.state.value.screen as Screen.Confirm).choice)
            assertEquals("$group", emptyMap<String, String>(), launcher.state.value.widgets)
            assertEquals("$group", emptyList<WidgetKind>(), launcher.state.value.allowedKinds)
        }
        // It kept its place, so it is back as soon as the app is.
        savedRules = Rules()
        assertEquals(1, start().state.value.widgets.size)
    }

    @Test fun `a hidden widget only gives up its place when it is needed`() {
        val hidden = HomeWidget(1, TileSize.WIDE, chats.provider)
        val shown = HomeWidget(2, TileSize.SMALL, noteList.provider)
        savedLayout = HomeLayout(grid = listOf(hidden.id, shown.id))
        listOf(hidden, shown).forEach { bound[it.number] = it.provider }
        val launcher = start()
        launcher.addToGrid(notes)
        assertEquals(listOf(hidden.id, shown.id, notes.id), savedLayout.grid)
        launcher.resizeWidget(shown, TileSize.TALL)
        assertEquals(listOf(shown.copy(size = TileSize.TALL).id, notes.id), savedLayout.grid)
        assertEquals(setOf(2), bound.keys)
    }

    @Test fun `widgets move, change size and go`() {
        asks = false
        savedLayout = HomeLayout(grid = listOf(notes.id, clock.id))
        val launcher = start()
        launcher.addWidget(noteList, TileSize.SMALL)
        launcher.moveWidget(savedLayout.widgets.single(), notes.id)
        launcher.resizeWidget(savedLayout.widgets.single(), TileSize.WIDE)
        val widget = HomeWidget(1, TileSize.WIDE, noteList.provider)
        assertEquals(listOf(widget.id, notes.id, clock.id), savedLayout.grid)
        launcher.removeWidget(widget)
        assertEquals(listOf(notes.id, clock.id), savedLayout.grid)
        assertEquals(emptyMap<Int, String?>(), bound)
    }

    @Test fun `on another phone a saved widget waits to be added again in its place`() {
        asks = false
        val saved = HomeWidget(1, TileSize.WIDE, noteList.provider)
        savedFile = SavedSetup(HomeLayout(grid = listOf(saved.id, notes.id)), Rules(), listOf("", "", ""))
        val launcher = start()
        launcher.restore(savedFile!!)
        assertEquals(emptySet<Int>(), launcher.state.value.readyWidgets)
        assertEquals(1, launcher.state.value.widgets.size)
        launcher.addWidgetAgain(saved)
        assertEquals(listOf(saved.copy(number = 2).id, notes.id), savedLayout.grid)
        assertEquals(setOf(2), launcher.state.value.readyWidgets)
        assertEquals(setOf(2), bound.keys)
    }

    @Test fun `a widget for search is added, resized, moved and removed there`() {
        val launcher = start()
        launcher.show(Screen.Widgets(forSearch = true))
        launcher.addWidget(noteList, TileSize.SMALL)
        launcher.answer(true)
        val widget = HomeWidget(1, TileSize.SMALL, noteList.provider)
        assertEquals(listOf(widget), savedGroups.widgets)
        assertEquals(HomeLayout(), savedLayout)
        assertEquals(Screen.Search, launcher.state.value.screen)
        assertEquals(setOf(widget.id), launcher.state.value.widgets.keys)
        val large = widget.copy(size = TileSize.TALL)
        launcher.resizeWidget(widget, TileSize.TALL)
        assertEquals(listOf(large), savedGroups.widgets)
        launcher.moveInSearch(large.id, null)
        assertEquals(large.id, savedGroups.order.last())
        launcher.removeWidget(large)
        assertEquals(emptyList<HomeWidget>(), savedGroups.widgets)
        assertEquals(emptyMap<Int, String?>(), bound)
    }

    @Test fun `search has room when the home screen is full`() {
        savedLayout = HomeLayout(grid = List(2) { HomeWidget(it + 1, TileSize.WIDE, noteList.provider).id })
        savedLayout.widgets.forEach { bound[it.number] = it.provider }
        asks = false
        val launcher = start()
        launcher.show(Screen.Widgets(forSearch = true))
        launcher.addWidget(noteList, TileSize.WIDE)
        assertEquals(listOf(HomeWidget(3, TileSize.WIDE, noteList.provider)), savedGroups.widgets)
        assertEquals(setOf(1, 2, 3), bound.keys)
        assertEquals(setOf(1, 2, 3), start().state.value.readyWidgets)
        assertEquals(setOf(1, 2, 3), bound.keys)
    }

    @Test fun `search hides widgets by the same rules and can add them again`() {
        asks = false
        val hidden = HomeWidget(1, TileSize.SMALL, chats.provider)
        val saved = HomeWidget(2, TileSize.WIDE, noteList.provider)
        savedGroups = SearchGroups().withWidget(hidden).withWidget(saved)
        val launcher = start()
        assertEquals(setOf(saved.id), launcher.state.value.widgets.keys)
        assertEquals(emptySet<Int>(), launcher.state.value.readyWidgets)
        launcher.addWidgetAgain(saved)
        val again = launcher.state.value.groups.widgets.first()
        assertEquals(noteList.provider to TileSize.WIDE, again.provider to again.size)
        assertEquals(setOf(again.number), launcher.state.value.readyWidgets)
        assertEquals(HomeLayout(), savedLayout)
    }

    @Test fun `the clock moves and changes and only a tall widget can be in its way`() {
        asks = false
        val launcher = start()
        launcher.changeLook { copy(height = ClockHeight.MIDDLE, side = ClockSide.LEFT) }
        launcher.changeLook { copy(size = ClockSize.SMALL, showsAppNames = false) }
        val look = HomeLook(ClockHeight.MIDDLE, ClockSide.LEFT, ClockSize.SMALL, showsAppNames = false)
        assertEquals(look, savedLayout.look)
        launcher.addWidget(noteList, TileSize.TALL)
        assertEquals(listOf<Event>(Event.Message(R.string.clock_and_tall)), events)
        launcher.addWidget(noteList, TileSize.SMALL)
        launcher.resizeWidget(savedLayout.widgets.single(), TileSize.TALL)
        assertEquals(TileSize.SMALL, savedLayout.widgets.single().size)
        launcher.changeLook { copy(height = ClockHeight.TOP) }
        launcher.resizeWidget(savedLayout.widgets.single(), TileSize.TALL)
        launcher.changeLook { copy(height = ClockHeight.MIDDLE) }
        assertEquals(TileSize.TALL, savedLayout.widgets.single().size)
        assertEquals(ClockHeight.TOP, savedLayout.look.height)
        assertEquals(List(3) { Event.Message(R.string.clock_and_tall) }, events)
        assertEquals(savedLayout.look, start().state.value.layout.look)
    }

    @Test fun `numbers left behind by a closed launcher are given back`() {
        val kept = HomeWidget(3, TileSize.SMALL, noteList.provider)
        bound += mapOf(3 to kept.provider, 7 to null)
        savedLayout = HomeLayout(grid = listOf(kept.id))
        start()
        assertEquals(setOf(3), bound.keys)
    }

    @Test fun `a new phone can start from a saved setup`() {
        savedSetup = Setup()
        savedFile = looser
        val launcher = start()
        launcher.readSetup("file")
        assertEquals(Screen.Home, launcher.state.value.screen)
        assertEquals(looser, SavedSetup(savedLayout, savedRules, savedIdeas))
        assertEquals(null, savedSetup)
        assertEquals(listOf<Event>(Event.ChooseHome), events)
    }

    @Test fun `restoring later asks first and never works at night`() {
        savedFile = looser
        val launcher = start()
        launcher.readSetup("file")
        assertEquals(Screen.Restore(looser), launcher.state.value.screen)
        assertEquals(Rules(), savedRules)
        now = time(23)
        launcher.restore(looser)
        assertEquals(Rules(), savedRules)
        now = time(12)
        launcher.restore(looser)
        assertEquals(looser.rules, savedRules)
    }

    @Test fun `a file from elsewhere changes nothing`() {
        val launcher = start()
        launcher.readSetup("file")
        assertEquals(Screen.Home, launcher.state.value.screen)
        assertEquals(listOf<Event>(Event.Message(R.string.cannot_use_file)), events)
    }

    @Test fun `a file changed by hand is cleaned up`() {
        val messy = SavedSetup(HomeLayout(List(9) { "a$it" } + "a0", listOf("a0", "b", "b")), Rules(mapOf("x" to "y", "app:a" to "NORMAL")), listOf("i".repeat(99)))
        val clean = messy.checked()
        assertEquals(HomeLayout(listOf("a0", "a1", "a2", "a3"), listOf("b")), clean.layout)
        assertEquals(setOf("app:a"), clean.rules.values.keys)
        assertEquals(listOf(40, 0, 0), clean.ideas.map { it.length })
    }

    @Test fun `pages stay closed at night`() {
        val launcher = start()
        launcher.openPage("page")
        now = time(23)
        launcher.openPage("page")
        assertEquals(listOf(Event.Page("page"), Event.Message(R.string.night_title)), events)
    }

    @Test fun `apps can be moved within and between the grid and dock`() {
        savedLayout = HomeLayout(dock = listOf(clock.id), grid = listOf(notes.id, feed.id, chat.id))
        val launcher = start()
        launcher.move(chat, toDock = false, before = notes.id)
        assertEquals(listOf(chat.id, notes.id, feed.id), savedLayout.grid)
        launcher.move(notes, toDock = true, before = null)
        assertEquals(HomeLayout(listOf(clock.id, notes.id), listOf(chat.id, feed.id)), savedLayout)
    }

    @Test fun `an app stays where it is when the dock is full`() {
        savedLayout = HomeLayout(dock = listOf(clock.id, chat.id, feed.id, phone.id), grid = listOf(notes.id))
        start().move(notes, toDock = true, before = null)
        assertEquals(listOf(notes.id), savedLayout.grid)
        assertEquals(listOf<Event>(Event.Message(R.string.dock_full)), events)
        start().move(phone, toDock = true, before = clock.id) // Moving within a full dock still works.
        assertEquals(phone.id, savedLayout.dock.first())
    }

    @Test fun `normal apps open at once`() {
        start().open(notes)
        assertEquals(listOf(Event.Open(notes, null)), events)
    }

    @Test fun `distracting apps wait first`() {
        val launcher = start()
        launcher.open(chat)
        assertEquals(Screen.Wait(chat), launcher.state.value.screen)
        assertTrue(events.isEmpty())
        launcher.openAfterWait(chat)
        assertEquals(Screen.Home, launcher.state.value.screen)
        assertEquals(listOf(Event.Open(chat, null)), events)
    }

    @Test fun `an app that becomes hidden during the wait stays closed`() {
        now = time(21, 59)
        val launcher = start()
        launcher.open(chat)
        now = time(22)
        launcher.openAfterWait(chat)
        assertTrue(events.isEmpty())
    }

    @Test fun `apps come and go with the time`() {
        val launcher = start()
        assertEquals(listOf("Notes", "Chat", "Browser", "Clock", "Phone"), launcher.labels())
        now = time(18, 30)
        launcher.refreshTime()
        assertTrue("Feed" in launcher.labels())
        now = time(23)
        launcher.refreshTime()
        assertEquals(listOf("Notes", "Clock", "Phone"), launcher.labels())
    }

    @Test fun `a stale tap on a hidden app does not open it`() {
        val launcher = start()
        now = time(23)
        launcher.open(browser)
        assertTrue(events.isEmpty())
        assertEquals(Screen.Home, launcher.state.value.screen)
    }

    @Test fun `protected apps ignore their group`() {
        savedRules = Rules(mapOf(Rules.appKey(phone.packageName) to Group.SCROLLING.name))
        start().open(phone)
        assertEquals(listOf(Event.Open(phone, null)), events)
    }

    @Test fun `browsers are searchable but never on the home screen`() {
        val state = start().state.value
        assertTrue(browser in state.available)
        assertFalse(browser in state.placeable)
    }

    @Test fun `tapping the clock opens the clock app`() {
        val launcher = start()
        launcher.openClock()
        assertEquals(listOf(Event.Open(clock, null)), events)
    }

    private val late = Hours(23 * 60, 7 * 60)

    private fun LauncherViewModel.question() = state.value.screen as Screen.Confirm

    @Test fun `looser rules ask first and then apply at once`() {
        val launcher = start()
        launcher.setNight(late)
        assertEquals(Rules().night, savedRules.night)
        launcher.confirm(launcher.question().choice)
        assertEquals(late, launcher.state.value.rules.night)
        assertEquals(late, savedRules.night)
        assertEquals(Screen.Settings, launcher.state.value.screen)
    }

    @Test fun `nothing gets looser at night, even if night begins during the question`() {
        now = time(21, 59)
        val launcher = start()
        launcher.setNight(late)
        now = time(22)
        launcher.confirm(launcher.question().choice)
        launcher.setGroup(chat, Group.NORMAL)
        launcher.confirm(launcher.question().choice)
        assertEquals(Rules(), savedRules)
        assertEquals(chat, launcher.question().app)
    }

    @Test fun `stricter rules still apply at night`() {
        now = time(23)
        val launcher = start()
        launcher.setGroup(notes, Group.MESSAGING)
        assertFalse("Notes" in launcher.labels())
    }

    @Test fun `a stricter change can be undone right away`() {
        val launcher = start()
        launcher.setNight(Hours(22 * 60, 18 * 60))
        assertFalse("Chat" in launcher.labels())
        launcher.undoChange(Rules.NIGHT)
        assertTrue("Chat" in launcher.labels())
        assertEquals(Rules().night, savedRules.night)
    }

    @Test fun `layout changes are saved and a full dock says so`() {
        val launcher = start()
        listOf(notes, chat, feed, clock).forEach(launcher::addToDock)
        assertEquals(4, savedLayout.dock.size)
        launcher.addToDock(phone)
        assertEquals(listOf(Event.Message(R.string.dock_full)), events)
        launcher.remove(chat)
        assertEquals(listOf(notes.id, feed.id, clock.id), savedLayout.dock)
    }

    @Test fun `only real opens are counted, and only for today`() {
        val launcher = start()
        launcher.open(chat)
        launcher.showHome()
        assertEquals(0, launcher.state.value.opens.of(chat.packageName))
        repeat(2) { launcher.open(chat); launcher.openAfterWait(chat) }
        assertEquals(2, savedOpens.of(chat.packageName))
        now += 24 * 60 * 60 * 1000L
        launcher.refreshTime()
        assertTrue(savedOpens.counts.isEmpty())
    }

    @Test fun `ideas take turns and empty ones are skipped`() {
        val launcher = start()
        launcher.setIdea(0, "Read")
        launcher.setIdea(2, "Walk")
        assertEquals(listOf("Read", "", "Walk"), savedIdeas)
        val shown = List(3) { launcher.open(chat); (launcher.state.value.screen as Screen.Wait).idea }
        assertEquals(listOf("Read", "Walk", "Read"), shown)
    }

    @Test fun `the setup suggests apps, gives them one rule and does not come back`() {
        savedSetup = Setup()
        val launcher = start()
        assertEquals(Screen.Setup, launcher.state.value.screen)
        val setup = launcher.state.value.setup!!
        assertEquals(listOf(chat, feed, browser), launcher.state.value.adjustable.filter(setup::isSelected))
        launcher.setupSelect(notes, true)
        launcher.setupSelect(browser, false)
        launcher.setupNight(late)
        launcher.finishSetup()
        assertEquals(Screen.Home, launcher.state.value.screen)
        assertEquals(null, savedSetup)
        val rules = launcher.state.value.rules
        assertEquals(late, rules.night)
        val groups = listOf(notes, chat, feed, browser, clock).map(launcher.state.value::group)
        assertEquals(listOf(Group.MESSAGING, Group.MESSAGING, Group.MESSAGING, Group.NORMAL, Group.NORMAL), groups)
        launcher.finishSetup()
        assertEquals(rules, savedRules)
    }

    @Test fun `apps installed after the setup follow the suggestions too`() {
        savedSetup = Setup()
        val launcher = start()
        launcher.finishSetup()
        val reddit = notes.copy(packageName = "com.reddit.frontpage")
        installed = InstalledApps(installed.all + reddit)
        appsChanged()
        assertEquals(Group.MESSAGING, launcher.state.value.group(reddit))
        assertEquals(Group.NORMAL, Rules().group(reddit.packageName, reddit.defaultGroup)) // Older launchers keep theirs.
    }

    @Test fun `leaving halfway continues the setup and applies nothing`() {
        savedSetup = Setup()
        start().run { setupNext(); setupNext(); setupHides(false); showHome() }
        assertEquals(Rules(), savedRules)
        val launcher = start()
        assertEquals(Screen.Setup, launcher.state.value.screen)
        assertEquals(SetupStep.NIGHT, launcher.state.value.setup?.step)
        launcher.setupBack()
        assertEquals(SetupStep.APPS, savedSetup?.step)
        launcher.finishSetup()
        now = time(23)
        launcher.refreshTime()
        assertTrue("Chat" in launcher.labels()) // Night hours were switched off.
    }

    @Test fun `without scrolling time, scrolling apps work like messaging ones`() {
        val launcher = start()
        assertFalse("Feed" in launcher.labels())
        launcher.setHasWindow(false)
        assertTrue(savedRules.hasWindow) // It is looser, so it asks first.
        launcher.confirm(launcher.question().choice)
        assertFalse(savedRules.hasWindow)
        assertTrue("Feed" in launcher.labels())
        launcher.open(feed)
        assertEquals(Screen.Wait(feed), launcher.state.value.screen)
        now = time(23)
        launcher.refreshTime()
        assertFalse("Feed" in launcher.labels())
        launcher.setHasWindow(true) // Stricter, so it applies even at night.
        assertTrue(savedRules.hasWindow)
        assertEquals(Group.SCROLLING, launcher.state.value.group(feed))
        launcher.undoChange(Rules.WINDOW_SWITCH)
        assertFalse(savedRules.hasWindow)
    }

    @Test fun `scrolling time can't be turned off at night`() {
        now = time(23)
        val launcher = start()
        launcher.setHasWindow(false)
        launcher.confirm(launcher.question().choice)
        assertTrue(savedRules.hasWindow)
    }

    @Test fun `labels chosen in the setup become the rules`() {
        savedSetup = Setup()
        val launcher = start()
        launcher.setupGroup(notes, Group.SCROLLING)
        launcher.setupGroup(chat, Group.SHORT_WAIT)
        launcher.setupSelect(browser, false)
        launcher.setupSelect(browser, true)
        launcher.finishSetup()
        val groups = listOf(notes, chat, browser, clock).map(launcher.state.value::group)
        assertEquals(listOf(Group.SCROLLING, Group.SHORT_WAIT, Group.BROWSER, Group.NORMAL), groups)
        assertFalse(savedRules.hasWindow) // Only the settings turn it on.
        assertTrue("Notes" in launcher.labels())
        launcher.setHasWindow(true)
        assertFalse("Notes" in launcher.labels())
    }

    @Test fun `a tap before the apps have loaded skips nothing`() {
        savedSetup = Setup(SetupStep.NIGHT)
        installed = InstalledApps()
        val launcher = start()
        launcher.setupNext()
        assertEquals(SetupStep.IDEAS, savedSetup?.step)
        launcher.finishSetup()
        assertEquals(SetupStep.IDEAS, savedSetup?.step)
    }

    @Test fun `without distracting apps the setup skips to the end`() {
        savedSetup = Setup(SetupStep.APPS)
        val launcher = start()
        listOf(chat, feed, browser).forEach { launcher.setupSelect(it, false) }
        launcher.setupNext()
        assertEquals(SetupStep.HOME, savedSetup?.step)
        launcher.setupBack()
        assertEquals(SetupStep.APPS, savedSetup?.step)
    }

    @Test fun `only apps that open at once have shortcuts`() = runTest(dispatcher) {
        val launcher = start()
        assertEquals(listOf(newNote), launcher.shortcuts(notes))
        assertEquals(listOf(newNote), launcher.shortcuts(phone))
        for (app in listOf(chat, feed, browser)) assertEquals(emptyList<Shortcut>(), launcher.shortcuts(app))
        launcher.setHasWindow(false)
        launcher.confirm(launcher.question().choice)
        assertEquals(emptyList<Shortcut>(), launcher.shortcuts(feed))
    }

    @Test fun `a shortcut never skips the wait`() {
        val launcher = start()
        launcher.openShortcut(notes, newNote, null)
        assertEquals(listOf(Event.OpenShortcut(notes, newNote, null)), events)
        launcher.openShortcut(chat, newNote, null)
        assertEquals(1, events.size)
        assertEquals(Screen.Wait(chat), launcher.state.value.screen)
    }

    @Test fun `a wallpaper that can't be made says so`() {
        start().useAsWallpaper()
        assertEquals(listOf(Event.Message(R.string.cannot_set_wallpaper)), events)
    }

    @Test fun `newly installed apps appear`() {
        val launcher = start()
        installed = InstalledApps(installed.all + app("New", Group.NORMAL))
        appsChanged()
        assertTrue("New" in launcher.labels())
    }
}

private object NoImage : ImageBitmap {
    override val width = 1
    override val height = 1
    override val colorSpace = ColorSpaces.Srgb
    override val hasAlpha = false
    override val config = ImageBitmapConfig.Argb8888
    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    override fun prepareToDraw() = Unit
}
