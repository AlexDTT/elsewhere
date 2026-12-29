package app.calm.launcher

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import app.calm.launcher.data.AppSource
import app.calm.launcher.data.BackgroundSource
import app.calm.launcher.data.LayoutSource
import app.calm.launcher.data.PauseSource
import app.calm.launcher.data.RulesSource
import app.calm.launcher.model.AppEntry
import app.calm.launcher.model.Background
import app.calm.launcher.model.Group
import app.calm.launcher.model.HomeLayout
import app.calm.launcher.model.Hours
import app.calm.launcher.model.InstalledApps
import app.calm.launcher.model.OpensToday
import app.calm.launcher.model.Rules
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
    private var appsChanged = {}
    private val events = mutableListOf<Event>()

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
            override fun observe(onChange: () -> Unit): () -> Unit { appsChanged = onChange; return {} }
        },
        object : LayoutSource {
            override fun load(apps: List<AppEntry>) = savedLayout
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
        },
        object : PauseSource {
            override fun loadIdeas() = savedIdeas
            override fun saveIdeas(ideas: List<String>) { savedIdeas = ideas }
            override fun loadOpens() = savedOpens
            override fun saveOpens(opens: OpensToday) { savedOpens = opens }
        },
        realTime = { real }, clock = { now }, io = dispatcher,
    ).also { viewModel -> CoroutineScope(dispatcher).launch { viewModel.events.collect { events += it } } }

    private fun LauncherViewModel.labels() = state.value.available.map { it.label }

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
