package io.github.alexdtt.elsewhere

import android.text.format.DateFormat
import android.widget.Button
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.Choice
import io.github.alexdtt.elsewhere.model.ClockColor
import io.github.alexdtt.elsewhere.model.ClockFont
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.ClockSide
import io.github.alexdtt.elsewhere.model.ClockSize
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.SetupStep
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.WidgetKind
import io.github.alexdtt.elsewhere.ui.AppActions
import io.github.alexdtt.elsewhere.ui.CalmTheme
import io.github.alexdtt.elsewhere.ui.ClockScreen
import io.github.alexdtt.elsewhere.ui.ConfirmScreen
import io.github.alexdtt.elsewhere.ui.HomeScreen
import io.github.alexdtt.elsewhere.ui.HomeWidgets
import io.github.alexdtt.elsewhere.ui.HomeWithSearch
import io.github.alexdtt.elsewhere.ui.LeaveScreen
import io.github.alexdtt.elsewhere.ui.RestoreScreen
import io.github.alexdtt.elsewhere.ui.SearchScreen
import io.github.alexdtt.elsewhere.ui.SettingsScreen
import io.github.alexdtt.elsewhere.ui.SetupActions
import io.github.alexdtt.elsewhere.ui.SetupScreen
import io.github.alexdtt.elsewhere.ui.WaitScreen
import io.github.alexdtt.elsewhere.ui.WidgetsScreen
import io.github.alexdtt.elsewhere.ui.rememberReveal
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Each screen on its own, with made-up apps. */
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val events = mutableListOf<String>()
    private val maps = fakeApp("Maps")
    private val mail = fakeApp("Mail")
    private val browser = fakeApp("Surf", Group.BROWSER)
    private val notes = fakeApp("Notes").copy(canUninstall = true)
    private val apps = listOf(mail, maps, browser)
    private val actions = AppActions(
        open = { app, _ -> events += "open ${app.label}" },
        addToGrid = { events += "grid ${it.label}" },
        addToDock = { events += "dock ${it.label}" },
        remove = { events += "remove ${it.label}" },
        canPlace = { it.defaultGroup != Group.BROWSER },
        shortcuts = { if (it.label == "Mail") listOf(Shortcut("new", "New message", null)) else emptyList() },
        openShortcut = { app, shortcut, _ -> events += "${shortcut.id} ${app.label}" },
        info = { events += "info ${it.label}" },
        uninstall = { events += "uninstall ${it.label}" },
        move = { app, inDock, before -> events += "move ${app.label} ${if (inDock) "dock" else "grid"} ${before?.substringBefore("/")}" },
    )

    private fun showHome(layout: HomeLayout, widgets: HomeWidgets = HomeWidgets()) = rule.setContent {
        CalmTheme {
            HomeScreen(
                apps + notes, layout, actions, now = 0, background = null,
                onSearch = { events += "search" }, onSettings = { events += "settings" },
                onClock = { events += "clock" }, onNotifications = { events += "notifications" },
                widgets = widgets,
                onCustomiseClock = { events += "customise" },
                onPlaceClock = { height, side -> events += "clock $height $side" },
            )
        }
    }

    /** Holds an icon until its menu would open, and then carries it to [to]. */
    private fun carry(from: SemanticsNodeInteraction, to: Offset, slowly: Int = 12) {
        val start = from.fetchSemanticsNode().boundsInRoot.center
        rule.onRoot().performTouchInput {
            down(start)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(slowly) { moveTo(start + (to - start) * ((it + 1f) / slowly)) }
            up()
        }
        rule.waitForIdle()
    }

    @Test fun iconsCanBeCarriedToAnotherPlace() {
        showHome(HomeLayout(dock = listOf(maps.id), grid = listOf(mail.id, notes.id)))
        val notesAt = rule.onNodeWithText("Notes").fetchSemanticsNode().boundsInRoot.center
        carry(rule.onNodeWithText("Mail"), notesAt)
        val dock = rule.onNodeWithContentDescription("Maps").fetchSemanticsNode().boundsInRoot
        carry(rule.onNodeWithText("Mail"), Offset(dock.left - 60f, dock.center.y))
        carry(rule.onNodeWithContentDescription("Maps"), notesAt)
        assertEquals(listOf("move Mail grid null", "move Mail dock ${maps.packageName}", "move Maps grid ${notes.packageName}"), events)
        rule.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test fun anIconInHandDoesNotSwipeOrOpenAnything() {
        showHome(HomeLayout(dock = listOf(maps.id)))
        carry(rule.onNodeWithContentDescription("Maps"), Offset(400f, 700f))
        assertEquals(listOf("move Maps grid null"), events)
        rule.onNodeWithContentDescription("Maps").performClick() // Afterwards everything works as before.
        assertEquals("open Maps", events.last())
    }

    @Test fun onlyAppsThatCanGoOfferUninstall() {
        showHome(HomeLayout(grid = listOf(mail.id, notes.id)))
        rule.onNodeWithText("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("Uninstall").assertDoesNotExist()
        Espresso.pressBack()
        rule.onNodeWithText("Notes").performTouchInput { longClick() }
        rule.onNodeWithText("Uninstall").performClick()
        assertEquals(listOf("uninstall Notes"), events)
    }

    private fun showSetup(start: SetupStep, isHome: Boolean = false, apps: List<AppEntry> = this.apps): () -> Setup {
        var setup by mutableStateOf(Setup(start))
        rule.setContent {
            CalmTheme {
                SetupScreen(setup, apps, listOf("", "", ""), { isHome }, SetupActions(
                    next = { setup = setup.next(apps) },
                    select = { app, on -> setup = setup.select(app, on) },
                    group = { app, group -> setup = setup.with(app, group) },
                    night = {}, hides = { setup = setup.copy(hidesAtNight = it) }, idea = { _, text -> events += text }, restore = { events += "restore" },
                    finish = { events += "finish $it" },
                ))
            }
        }
        return { setup }
    }

    @Test fun setupSuggestsAppsAndLetsPeopleChangeThem() {
        val setup = showSetup(SetupStep.APPS)
        rule.onNodeWithText("Surf").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithText("Maps").assertIsOff().performClick().assertIsOn()
        assertEquals(listOf(maps), apps.filter(setup()::isSelected))
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Quiet nights").assertIsDisplayed()
    }

    @Test fun setupFoldsAwayTheAppsThatSurelyHelp() {
        val setup = showSetup(SetupStep.APPS, apps = apps + listOf("Bank", "Sums").map { fakeApp(it).copy(isCalm = true) })
        rule.onNodeWithText("You decide").assertIsDisplayed()
        rule.onNodeWithText("Bank").assertDoesNotExist()
        rule.onNodeWithText("2 apps that help you").performScrollTo().performClick()
        rule.onNodeWithText("Bank").performScrollTo().assertIsOff().performClick().assertIsOn()
        assertTrue(setup().changed.isNotEmpty())
    }

    @Test fun setupLetsPeopleLabelTheirApps() {
        val setup = showSetup(SetupStep.APPS)
        rule.onNodeWithText("Distracting", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("Maps").performClick()
        rule.onNodeWithText("Distracting", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Same as Distracting", substring = true).performClick()
        assertEquals(Group.SCROLLING, setup().group(maps))
        rule.onNodeWithText("Continue").performClick()
        rule.onAllNodesWithText("From").assertCountEquals(1) // Scrolling time is only in the settings.
    }

    @Test fun setupIdeasAreOptional() {
        val setup = showSetup(SetupStep.IDEAS)
        rule.onNodeWithText("Optional", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Skip").performClick()
        assertEquals(SetupStep.TRY, setup().step)
    }

    @Test fun theSetupCanBeSavedAndRestored() {
        showSettings(Rules())
        rule.onNodeWithText("Save to a file").performScrollTo().performClick()
        rule.onNodeWithText("Restore from a file").performScrollTo().performClick()
        assertEquals(listOf("save", "restore"), events)
    }

    @Test fun aNewPhoneCanStartFromASavedSetup() {
        showSetup(SetupStep.WELCOME)
        rule.onNodeWithText("Use a saved setup").performClick()
        assertEquals(listOf("restore"), events)
    }

    @Test fun restoringAsksFirstAndNeverAtNight() {
        rule.mainClock.autoAdvance = false
        var minute by mutableStateOf(12 * 60)
        rule.setContent { CalmTheme { RestoreScreen(Rules(), minute, { events += "keep" }, { events += "restore" }, clock = { rule.mainClock.currentTime }) } }
        rule.onNodeWithText("Restore").assertIsNotEnabled()
        rule.mainClock.advanceTimeBy(10_500)
        rule.onNodeWithText("Restore").assertIsEnabled().performClick()
        assertEquals(listOf("restore"), events)
        minute = 23 * 60
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Restore").assertDoesNotExist()
        rule.onNodeWithText("Not during night hours").assertIsDisplayed()
    }

    @Test fun iconsCanBeMovedWithoutDragging() {
        showHome(HomeLayout(grid = listOf(mail.id, notes.id)))
        fun actions(name: String) = rule.onNodeWithText(name).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move later"), actions("Mail").map { it.label })
        actions("Mail").single().let { rule.runOnIdle { it.action() } }
        assertEquals(listOf("Move earlier"), actions("Notes").map { it.label })
        actions("Notes").single().let { rule.runOnIdle { it.action() } }
        assertEquals(listOf("move Mail grid null", "move Notes grid test.mail"), events)
    }

    @Test fun theBackgroundCanBecomeTheWallpaper() {
        showSettings(Rules())
        rule.onNodeWithText("Also use as phone wallpaper").performScrollTo().performClick()
        assertEquals(listOf("wallpaper"), events)
    }

    @Test fun scrollingTimeCanBeSwitchedOff() {
        showSettings(Rules())
        rule.onNodeWithText("Use scrolling time").performScrollTo().assertIsOn().performClick()
        assertEquals(listOf("window false"), events)
    }

    @Test fun withoutScrollingTimeItsHoursAreGone() {
        showSettings(Rules(mapOf(Rules.WINDOW_SWITCH to Rules.OFF)))
        rule.onNodeWithText("Use scrolling time").performScrollTo().assertIsOff()
        rule.onAllNodesWithText("From").assertCountEquals(1) // Only the night has hours.
    }

    @Test fun setupAsksForTheHomeAppOnlyWhenNeeded() {
        showSetup(SetupStep.HOME)
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText("Choose home app").performClick()
        assertEquals(listOf("finish false", "finish true"), events)
    }

    @Test fun setupIsReadyWhenItIsAlreadyTheHomeApp() {
        showSetup(SetupStep.HOME, isHome = true)
        rule.onNodeWithText("Not now").assertDoesNotExist()
        rule.onNodeWithText("Done").performClick()
        assertEquals(listOf("finish false"), events)
    }

    private fun showSearch(shown: List<AppEntry> = apps, start: SearchGroups = SearchGroups(), widgets: HomeWidgets = HomeWidgets()) = rule.setContent {
        var groups by remember { mutableStateOf(start) }
        CalmTheme {
            SearchScreen(
                shown, HomeLayout(), actions, groups, { events += "settings" }, { events += "close" },
                onMove = { app, category -> groups = groups.with(app, category) }, onRename = { category, name -> groups = groups.renamed(category, name) },
                onResize = { category, size -> groups = groups.resized(category, size) },
                widgets = widgets,
                onPlace = { id, before -> groups = groups.placed(id, before) },
            )
        }
    }

    private fun top(name: String) = rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.top

    @Test fun aWidgetStandsAmongTheGroupsAndMoves() {
        showSearch(listOf(fakeApp("Tool").copy(category = Category.TOOLS)), SearchGroups().withWidget(agenda), widgets())
        rule.onNodeWithContentDescription("Agenda").assertIsDisplayed()
        rule.onNodeWithText("Tools").assertIsDisplayed()
        val group = { rule.onNodeWithText("Tools").fetchSemanticsNode().boundsInRoot.top }
        assertTrue(top("Agenda") < group())
        rule.onNodeWithContentDescription("Agenda").performTouchInput { longClick() }
        rule.onNodeWithText("Move earlier").assertDoesNotExist()
        rule.onNodeWithText("Move later").performClick()
        rule.waitForIdle()
        assertTrue(top("Agenda") > group())
        rule.onNodeWithContentDescription("Agenda").performTouchInput { longClick() }
        rule.onNodeWithText("Remove").performClick()
        assertEquals(listOf("remove 5"), events)
    }

    @Test fun searchOffersWidgetsAndHidesThemWhileSearching() {
        showSearch(start = SearchGroups().withWidget(agenda), widgets = widgets())
        rule.onNodeWithText("Add widget").performScrollTo().performClick()
        assertEquals(listOf("add widget"), events)
        rule.onNode(hasSetTextAction()).performTextInput("ma")
        rule.onNodeWithContentDescription("Agenda").assertDoesNotExist()
    }

    private fun showSettings(rules: Rules) = rule.setContent {
        CalmTheme {
            SettingsScreen(
                apps, rules, { it.defaultGroup }, {}, {}, { events += "window $it" }, { app, group -> events += "${app.label} $group" },
                now = System.currentTimeMillis(), realNow = 0, onUndo = { events += "undo $it" },
                listOf("", "Read", ""), { index, text -> events += "idea $index $text" },
                startsTyping = false, { events += "typing $it" }, showsNames = true, { events += "names $it" }, showsAppNames = true, { events += "app names $it" }, { events += "customise" }, hasPhoto = false, { events += "photo" }, {}, { events += "wallpaper" }, { events += "home app" },
                onSaveSetup = { events += "save" }, onRestoreSetup = { events += "restore" }, onPage = { events += it },
            )
        }
    }

    @Test fun waitOnlyLetsYouOpenAfterTenSeconds() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CalmTheme { WaitScreen(maps, opensToday = 3, idea = "10 push-ups", { events += "open" }, { events += "cancel" }, clock = { rule.mainClock.currentTime }) }
        }
        rule.mainClock.advanceTimeBy(9_500)
        rule.onNodeWithText("Open").assertIsNotEnabled().performClick()
        assertTrue(events.isEmpty())
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Still want to open it?").assertIsDisplayed()
        rule.onNodeWithText("Open").assertIsEnabled().performClick()
        assertEquals(listOf("open"), events)
    }

    @Test fun neverMindWorksDuringTheWait() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CalmTheme { WaitScreen(maps, opensToday = 3, idea = "10 push-ups", { events += "open" }, { events += "cancel" }, clock = { rule.mainClock.currentTime }) }
        }
        rule.onNodeWithText("Take a moment").assertIsDisplayed()
        rule.onNodeWithText("Opened 3 times today").assertIsDisplayed()
        rule.onNodeWithText("10 push-ups").assertIsDisplayed()
        rule.onNodeWithText("Never mind").performClick()
        assertEquals(listOf("cancel"), events)
    }

    @Test fun homeShowsOnlyPlacedApps() {
        showHome(HomeLayout(dock = listOf(maps.id), grid = listOf(mail.id, "gone/Main")))
        rule.onNodeWithContentDescription("Maps").performClick()
        rule.onNodeWithText("Mail").performClick()
        rule.onNodeWithText("Surf").assertDoesNotExist()
        assertEquals(listOf("open Maps", "open Mail"), events)
    }

    @Test fun homeGestures() {
        showHome(HomeLayout(), widgets())
        rule.onRoot().performTouchInput { swipeDown(startY = height * 0.4f, endY = height * 0.7f) }
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        rule.onRoot().performTouchInput { longClick(center) }
        rule.onNodeWithText("Launcher settings").performClick()
        rule.onRoot().performTouchInput { longClick(center) }
        rule.onNodeWithText("Add widget").performClick()
        assertEquals(listOf("notifications", "search", "settings", "add widget"), events)
    }

    private val agenda = HomeWidget(5, TileSize.WIDE, "test.mail/Agenda")

    /** A widget with a button that fills it, as an app would draw it. */
    private fun widgets(ready: Boolean = true) = HomeWidgets(
        shown = mapOf(agenda.id to "Agenda"), ready = if (ready) setOf(agenda.number) else emptySet(),
        view = { context, number -> Button(context).apply { text = "Today"; setOnClickListener { events += "tap $number" } } },
        add = { events += "add widget" }, addAgain = { events += "again ${it.number}" },
        resize = { widget, size -> events += "size ${widget.number} $size" }, remove = { events += "remove ${it.number}" },
        move = { widget, before -> events += "move ${widget.number} ${before?.substringBefore("/")}" },
    )

    @Test fun aWidgetTakesItsSquaresAndItsAppAnswersTaps() {
        showHome(HomeLayout(grid = listOf(mail.id, notes.id, agenda.id)), widgets())
        val widget = rule.onNodeWithContentDescription("Agenda").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val icon = rule.onNodeWithText("Mail").fetchSemanticsNode().boundsInRoot
        assertTrue(widget.width > icon.width * 3.5f)
        assertTrue(widget.height > icon.height * 1.8f)
        assertTrue(widget.top >= icon.bottom)
        rule.onNodeWithContentDescription("Agenda").performTouchInput { click() }
        rule.waitUntil { events.isNotEmpty() } // Android passes a tap on a moment later.
        assertEquals(listOf("tap 5"), events)
    }

    @Test fun holdingAWidgetOpensItsMenuWithoutTappingIt() {
        showHome(HomeLayout(grid = listOf(agenda.id)), widgets())
        rule.onNodeWithContentDescription("Agenda").performTouchInput { longClick() }
        rule.onNodeWithText("Size").performClick()
        rule.onNodeWithText("Large (2×2)").assertDoesNotExist()
        rule.onNodeWithText("Tall (1×2)").performClick()
        rule.onNodeWithContentDescription("Agenda").performTouchInput { longClick() }
        rule.onNodeWithText("Remove from home screen").performClick()
        assertEquals(listOf("size 5 TALL", "remove 5"), events)
    }

    @Test fun aWidgetCanBeCarriedToTheTop() {
        showHome(HomeLayout(grid = listOf(mail.id, notes.id, agenda.id)), widgets())
        val top = rule.onNodeWithText("Mail").fetchSemanticsNode().boundsInRoot.top
        val widget = rule.onNodeWithContentDescription("Agenda")
        val from = widget.fetchSemanticsNode().boundsInRoot
        carry(widget, Offset(from.center.x, top + from.height / 2))
        assertEquals(listOf("move 5 test.mail"), events)
    }

    @Test fun swipingUpOnAWidgetOpensSearch() {
        showHome(HomeLayout(grid = listOf(agenda.id)), widgets())
        rule.onNodeWithContentDescription("Agenda").performTouchInput { swipeUp(startY = centerY, endY = centerY - 500f) }
        assertEquals(listOf("search"), events)
    }

    @Test fun aWidgetFromAnotherPhoneCanBeAddedAgain() {
        showHome(HomeLayout(grid = listOf(agenda.id)), widgets(ready = false))
        rule.onNodeWithText("Tap to add it again").performClick()
        assertEquals(listOf("again 5"), events)
    }

    /** The part of the clock that is always there. */
    private fun clock() = rule.onNode(hasClickLabel("Show alarms"))

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test fun theClockSnapsToWhereItIsCarried() {
        showHome(HomeLayout(grid = listOf(mail.id)))
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        carry(clock(), Offset(40f, screen.height * 0.75f))
        carry(clock(), Offset(screen.width - 40f, screen.height * 0.4f))
        assertEquals(listOf("clock BOTTOM LEFT", "clock MIDDLE RIGHT"), events)
    }

    @Test fun theClockStandsWhereItWasPut() {
        val ids = listOf(mail.id, notes.id, maps.id) + List(3) { "gone$it/Main" } // Only the ones that are here count.
        showHome(HomeLayout(grid = ids, look = HomeLook(ClockHeight.BOTTOM, ClockSide.RIGHT, showsDate = false)))
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val time = clock().fetchSemanticsNode().boundsInRoot
        assertTrue(time.top > screen.height / 2)
        assertTrue(time.center.x > screen.width / 2)
        assertTrue(rule.onNodeWithText("Mail").fetchSemanticsNode().boundsInRoot.top < screen.height / 4)
    }

    @Test fun appsStandAboveAndBelowAClockInTheMiddle() {
        val many = (1..9).map { fakeApp("App $it") }
        rule.setContent {
            CalmTheme { HomeScreen(many, HomeLayout(grid = many.map { it.id }, look = HomeLook(ClockHeight.MIDDLE)), actions, 0, null, {}, {}, {}) }
        }
        val time = clock().fetchSemanticsNode().boundsInRoot
        assertTrue(rule.onNodeWithText("App 8").fetchSemanticsNode().boundsInRoot.bottom <= time.top)
        assertTrue(rule.onNodeWithText("App 9").fetchSemanticsNode().boundsInRoot.top >= time.bottom)
    }

    @Test fun holdingTheClockOffersItsStyle() {
        showHome(HomeLayout())
        clock().performTouchInput { longClick() }
        rule.onNodeWithText("Customise clock").performClick()
        val moves = clock().fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move to the middle", "Move to the bottom", "Move to the left", "Move to the right"), moves.map { it.label })
        rule.runOnUiThread { moves[1].action() }
        assertEquals(listOf("customise", "clock BOTTOM CENTER"), events)
    }

    @Test fun hiddenAppNamesAreStillReadOut() {
        showHome(HomeLayout(grid = listOf(mail.id), look = HomeLook(showsAppNames = false)))
        rule.onNodeWithText("Mail").assertDoesNotExist()
        rule.onNodeWithContentDescription("Mail").performClick()
        assertEquals(listOf("open Mail"), events)
    }

    @Test fun theClockCanBeStyled() {
        var look by mutableStateOf(HomeLook())
        rule.setContent { CalmTheme { ClockScreen(0, look, null) { look = look.it() } } }
        for (choice in listOf("Small", "Sand", "Serif", "Show the date")) rule.onNodeWithText(choice).performScrollTo().performClick()
        assertEquals(HomeLook(size = ClockSize.SMALL, color = ClockColor.SAND, font = ClockFont.SERIF, showsDate = false), look)
        rule.onNodeWithText("Sand").assertIsSelected()
    }

    @Test fun aHiddenWidgetIsNotShown() {
        showHome(HomeLayout(grid = listOf(agenda.id, mail.id)), HomeWidgets())
        rule.onNodeWithContentDescription("Agenda").assertDoesNotExist()
        rule.onNodeWithText("Mail").assertIsDisplayed()
    }

    @Test fun aWidgetIsChosenWithItsSize() {
        val kind = WidgetKind("test.mail/Agenda", "Agenda", TileSize.WIDE)
        rule.setContent { CalmTheme { WidgetsScreen(apps, listOf(kind), { null }) { chosen, size -> events += "${chosen.label} $size" } } }
        rule.onNodeWithText("Mail").assertIsDisplayed()
        rule.onNodeWithText("Maps").assertDoesNotExist()
        rule.onNodeWithText("Agenda").performClick()
        rule.onNodeWithText("Suggested", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Small (1×1)").performClick()
        assertEquals(listOf("Agenda SMALL"), events)
    }

    @Test fun swipingUpFromTheDockOpensSearchAndNotTheApp() {
        showHome(HomeLayout(dock = listOf(maps.id)))
        rule.onNodeWithContentDescription("Maps").performTouchInput { swipeUp(startY = centerY, endY = centerY - 600f) }
        assertEquals(listOf("search"), events)
    }

    @Test fun tappingTheClockOpensTheClockApp() {
        showHome(HomeLayout())
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        rule.onNodeWithText(DateFormat.format(pattern, Date(0)).toString(), useUnmergedTree = true).performClick()
        assertEquals(listOf("clock"), events)
    }

    @Test fun holdingAnAppOffersToRemoveIt() {
        showHome(HomeLayout(grid = listOf(mail.id)))
        rule.onNodeWithText("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("Remove from home screen").performClick()
        assertEquals(listOf("remove Mail"), events)
    }

    @Test fun holdingAnAppShowsItsShortcuts() {
        showHome(HomeLayout(grid = listOf(mail.id, maps.id)))
        rule.onNodeWithText("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("New message").performClick()
        rule.onNodeWithText("Maps").performTouchInput { longClick() }
        rule.onNodeWithText("New message").assertDoesNotExist()
        rule.onNodeWithText("App info").performClick()
        assertEquals(listOf("new Mail", "info Maps"), events)
    }

    @Test fun holdingAnAppInSearchPutsTheKeyboardAway() {
        // After a key press, Android gives text fields the focus back.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        showSearch()
        rule.onNode(hasSetTextAction()).performClick().assertIsFocused()
        rule.onNodeWithContentDescription("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("App info").performClick()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test fun searchFiltersAndGoOpensTheFirstResult() {
        showSearch()
        rule.onNode(hasSetTextAction()).performTextInput("map")
        rule.onNodeWithText("Mail").assertDoesNotExist()
        rule.onNode(hasStateDescription("Best match")).assertTextEquals("Maps")
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("open Maps"), events)
    }

    @Test fun appsAreGroupedAndALargeGroupOpens() {
        val tools = (1..6).map { fakeApp("Tool$it").copy(category = Category.TOOLS) }
        showSearch(tools + fakeApp("Bank").copy(category = Category.MONEY))
        rule.onNodeWithText("Travel").assertDoesNotExist()
        rule.onNodeWithContentDescription("Bank").performClick()
        rule.onNodeWithText("Tool6").assertDoesNotExist()
        rule.onNodeWithText("Tools").performClick()
        rule.onNodeWithText("Tool6").performClick()
        assertEquals(listOf("open Bank", "open Tool6"), events)
        Espresso.pressBack()
        rule.onNodeWithText("Money").assertIsDisplayed()
        rule.onNodeWithText("Choose home app").assertDoesNotExist()
    }

    @Test fun theBestMatchStaysInSightWhileTyping() {
        showSearch((10..99).map { fakeApp("Tool$it") } + fakeApp("Best tool"))
        rule.onNode(hasSetTextAction()).performTextInput("tool")
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(85)
        rule.onNode(hasSetTextAction()).performTextReplacement("t")
        rule.onNode(hasStateDescription("Best match")).assertIsDisplayed().assertTextEquals("Tool10")
    }

    @Test fun searchOnlyStartsTypingWhenAsked() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        showSearch()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test fun searchCanStartWithTheKeyboard() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        showSearch(start = SearchGroups(startsTyping = true))
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test fun aLargerGroupShowsMoreApps() {
        showSearch((1..9).map { fakeApp("Tool$it").copy(category = Category.TOOLS) })
        rule.onNodeWithContentDescription("Tool7").assertDoesNotExist()
        val small = rule.onNodeWithText("Tools").getUnclippedBoundsInRoot()
        rule.onNodeWithText("Tools").performTouchInput { longClick(bottomCenter) }
        rule.onNodeWithText("Size").performClick()
        rule.onNodeWithText("Wide (2×1)").performClick()
        val wide = rule.onNodeWithText("Tools").getUnclippedBoundsInRoot()
        assertTrue(wide.width > small.width * 2)
        assertEquals(small.height.value, wide.height.value, 1f)
        rule.onNodeWithContentDescription("Tool7").performClick()
        assertEquals(listOf("open Tool7"), events)
        rule.onNodeWithText("Tools").performTouchInput { longClick(bottomCenter) }
        rule.onNodeWithText("Size").performClick()
        rule.onNodeWithText("Tall (1×2)").performClick()
        val tall = rule.onNodeWithText("Tools").getUnclippedBoundsInRoot()
        assertEquals(small.width.value, tall.width.value, 1f)
        assertTrue(tall.height > small.height * 2)
    }

    @Test fun hiddenGroupNamesCanStillBeHeardAndOpened() {
        showSearch(listOf(fakeApp("Tool").copy(category = Category.TOOLS)), SearchGroups(showsNames = false))
        rule.onNodeWithText("Tools").assertDoesNotExist()
        rule.onNodeWithContentDescription("Tools").performTouchInput { click(Offset(width * 0.75f, height * 0.75f)) }
        rule.onNodeWithText("Tools").assertIsDisplayed() // Inside the group, its name is the title.
    }

    @Test fun searchSettingsCanBeSwitched() {
        showSettings(Rules())
        rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 400) }
        rule.onNodeWithText("Open with the keyboard ready").performScrollTo().performClick()
        rule.onNodeWithText("Show group names").performScrollTo().performClick()
        assertEquals(listOf("typing true", "names false"), events)
    }

    @Test fun anAppMovesToAnotherGroup() {
        showSearch(listOf(fakeApp("Bank").copy(category = Category.OTHER), fakeApp("Tool").copy(category = Category.TOOLS)))
        rule.onNodeWithContentDescription("Bank").performTouchInput { longClick() }
        rule.onNodeWithText("Move to group").performClick()
        rule.onNodeWithText("Money").performClick()
        rule.onNodeWithText("Money").assertIsDisplayed()
        rule.onNodeWithText("Other").assertDoesNotExist()
        assertTrue(events.isEmpty())
    }

    @Test fun aGroupClosesWhenItsLastAppMovesAway() {
        showSearch(listOf(fakeApp("Bank").copy(category = Category.OTHER), fakeApp("Tool").copy(category = Category.TOOLS)))
        rule.onNodeWithText("Other").performClick()
        rule.onNodeWithText("Bank").performTouchInput { longClick() }
        rule.onNodeWithText("Move to group").performClick()
        rule.onNodeWithText("Tools").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Tools").assertIsDisplayed()
        rule.onNodeWithText("Launcher settings").assertIsDisplayed()
    }

    @Test fun aGroupCanBeRenamedAndGetsItsNameBack() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        showSearch(listOf(fakeApp("Tool").copy(category = Category.TOOLS)))
        rule.onNodeWithText("Tools").performTouchInput { longClick() }
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction() and isFocused()).performTextInput("Handy")
        rule.onNodeWithText("Save").performClick()
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        rule.onNodeWithText("Handy").performTouchInput { longClick() }
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction() and isFocused()).performTextClearance()
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Tools").assertIsDisplayed()
    }

    @Test fun anEmptySpotInAGroupClosesIt() {
        showSearch((1..6).map { fakeApp("Tool$it").copy(category = Category.TOOLS) })
        rule.onNodeWithText("Tools").performClick()
        rule.onNodeWithText("Tool6").performClick()
        assertEquals(listOf("open Tool6"), events)
        rule.onNodeWithText("Tool6").assertIsDisplayed()
        rule.onRoot().performTouchInput { click(Offset(centerX, height * 0.8f)) }
        rule.waitForIdle()
        rule.onNodeWithText("Tool6").assertDoesNotExist()
        rule.onNodeWithText("Tools").assertIsDisplayed()
        assertEquals(listOf("open Tool6"), events)
    }

    @Test fun pullingSearchDownClosesItOnlyFromTheTop() {
        // Enough apps in different groups to make the list scroll.
        showSearch(Category.entries.map { fakeApp("App$it").copy(category = it) })
        fun swipe(down: Boolean) = rule.onRoot().performTouchInput {
            if (down) swipeDown(height * 0.4f, height * 0.7f) else swipeUp(height * 0.8f, height * 0.3f)
        }
        swipe(down = false)
        rule.waitForIdle()
        swipe(down = true) // Only brings the list back to its top.
        rule.waitForIdle()
        assertTrue(events.isEmpty())
        repeat(2) { if (events.isEmpty()) { swipe(down = true); rule.waitForIdle() } }
        assertEquals(listOf("close"), events)
    }

    @Test fun pullingDownBesideTheListClosesSearch() {
        showSearch()
        rule.onNode(hasSetTextAction()).performTouchInput { swipeDown(startY = centerY, endY = centerY + 600f) }
        assertEquals(listOf("close"), events)
    }

    /** The home screen with search over it, as in the app. */
    private fun showBoth() {
        var searching by mutableStateOf(false)
        rule.setContent {
            CalmTheme {
                HomeWithSearch(
                    rememberReveal(), searching,
                    home = { drag -> HomeScreen(apps, HomeLayout(listOf(maps.id)), actions, 0, null, { searching = true; events += "search" }, {}, {}, onDrag = drag) },
                    search = { drag -> SearchScreen(apps, HomeLayout(), actions, SearchGroups(), {}, { searching = false; events += "close" }, { _, _ -> }, { _, _ -> }, { _, _ -> }, searching, drag) },
                )
            }
        }
    }

    @Test fun searchFollowsTheFingerAndGoesBackIfItReturns() {
        showBoth()
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
        rule.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -40f)) }
            repeat(10) { moveBy(Offset(0f, 40f)) }
            up()
        }
        rule.waitForIdle()
        assertTrue(events.isEmpty())
        rule.onNodeWithContentDescription("Maps").performClick()
        assertEquals(listOf("open Maps"), events)
    }

    @Test fun searchOpensAndClosesOverTheHomeScreen() {
        showBoth()
        rule.onRoot().performTouchInput { swipeUp(height * 0.7f, height * 0.4f) }
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        // A pull that goes back up again leaves search open.
        rule.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 40f)) }
            repeat(10) { moveBy(Offset(0f, -40f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf("search"), events)
        rule.onRoot().performTouchInput { swipeDown(height * 0.4f, height * 0.7f) }
        rule.waitForIdle()
        assertEquals(listOf("search", "close"), events)
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test fun pullingDownOnTheHomeScreenDoesNotShowSearch() {
        showBoth()
        rule.onRoot().performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, 40f)) } }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction(), useUnmergedTree = true).assertDoesNotExist()
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
        assertTrue(events.isEmpty())
    }

    @Test fun searchMovesTheWayTheFingerDoes() {
        showBoth()
        fun top() = rule.onNode(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        rule.onRoot().performTouchInput { swipeUp(height * 0.7f, height * 0.4f) }
        rule.waitForIdle()
        val open = top()
        rule.onRoot().performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, 40f)) } }
        rule.waitForIdle()
        assertTrue("Search went up while the finger went down", top() > open)
        rule.onRoot().performTouchInput { up() }
    }

    @Test fun aTapWhileSearchClosesReachesTheHomeScreen() {
        showBoth()
        rule.onRoot().performTouchInput { swipeUp(height * 0.7f, height * 0.4f) }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { swipeDown(height * 0.4f, height * 0.7f) }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithContentDescription("Maps").performClick()
        assertEquals(listOf("search", "close", "open Maps"), events)
    }

    @Test fun ideasCanBeWritten() {
        showSettings(Rules())
        rule.onNodeWithText("Read").performScrollTo().performTextReplacement("Call Ana")
        assertEquals(listOf("idea 1 Call Ana"), events)
    }

    @Test fun browsersCannotBePlacedOnTheHomeScreen() {
        showSearch()
        rule.onNodeWithContentDescription("Surf").performTouchInput { longClick() }
        rule.onNodeWithText("Add to home screen").assertDoesNotExist()
        rule.onNodeWithText("App info").performClick()
        rule.onNodeWithContentDescription("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("Add to home screen").performClick()
        assertEquals(listOf("info Surf", "grid Mail"), events)
    }

    @Test fun settingsOfferHomeAppAtTheTopAndPhotoChoice() {
        showSettings(Rules())
        rule.onNodeWithText("Choose home app").assertIsDisplayed().performClick()
        rule.onNodeWithText("Choose photo").performScrollTo().performClick()
        assertEquals(listOf("home app", "photo"), events)
    }

    private fun showQuestion(choice: Choice, app: AppEntry? = null, minute: Int = 12 * 60) = rule.setContent {
        CalmTheme {
            ConfirmScreen(
                choice, app, Rules(), minute, { events += "keep" }, { events += "change" }, clock = { rule.mainClock.currentTime },
            )
        }
    }

    private val later = Rules().chooseNight(Hours(23 * 60, 7 * 60), now = 0)

    @Test fun looserHoursCanOnlyBeConfirmedAfterTenSeconds() {
        rule.mainClock.autoAdvance = false
        showQuestion(later)
        rule.onNodeWithText("Night hours will change", substring = true).assertIsDisplayed()
        rule.mainClock.advanceTimeBy(9_500)
        rule.onNodeWithText("Change").assertIsNotEnabled()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Change").assertIsEnabled().performClick()
        rule.onNodeWithText("Keep my hours").performClick()
        assertEquals(listOf("change", "keep"), events)
    }

    @Test fun nothingCanBeLoosenedAtNight() {
        showQuestion(later, minute = 23 * 60)
        rule.onNodeWithText("Not during night hours").assertIsDisplayed()
        rule.onNodeWithText("Change").assertDoesNotExist()
        rule.onNodeWithText("OK").performClick()
        assertEquals(listOf("keep"), events)
    }

    @Test fun looserAppsNameTheApp() {
        showQuestion(Rules().chooseGroup(maps.packageName, Group.MESSAGING, Group.NORMAL, now = 0), maps)
        rule.onNodeWithText("Maps will change from “Distracting” to “Always available”.").assertIsDisplayed()
        rule.onNodeWithText("Keep it as it is").assertIsDisplayed()
    }

    @Test fun aStricterChangeOffersUndo() {
        showSettings(Rules().run { with(chooseNight(Hours(22 * 60, 18 * 60), now = 0), now = 0) })
        rule.onNodeWithText("Undo").assertIsDisplayed().performClick()
        assertEquals(listOf("undo night"), events)
    }

    @Test fun leavingTheLauncherAsksFirst() {
        rule.setContent { CalmTheme { LeaveScreen({ events += "stay" }, { events += "leave" }) } }
        rule.onNodeWithText("Are you sure?").assertIsDisplayed()
        rule.onNodeWithText("Keep Elsewhere").performClick()
        rule.onNodeWithText("Choose another home app").performClick()
        assertEquals(listOf("stay", "leave"), events)
    }
}
