package app.calm.launcher

import android.text.format.DateFormat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import app.calm.launcher.model.AppEntry
import app.calm.launcher.model.Category
import app.calm.launcher.model.Choice
import app.calm.launcher.model.Group
import app.calm.launcher.model.HomeLayout
import app.calm.launcher.model.Hours
import app.calm.launcher.model.Rules
import app.calm.launcher.ui.AppActions
import app.calm.launcher.ui.CalmTheme
import app.calm.launcher.ui.HomeScreen
import app.calm.launcher.ui.SearchScreen
import app.calm.launcher.ui.ConfirmScreen
import app.calm.launcher.ui.LeaveScreen
import app.calm.launcher.ui.SettingsScreen
import app.calm.launcher.ui.WaitScreen
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.test.espresso.Espresso
import org.junit.Rule
import org.junit.Test

/** Each screen on its own, with made-up apps. */
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    private val events = mutableListOf<String>()
    private val maps = fakeApp("Maps")
    private val mail = fakeApp("Mail")
    private val browser = fakeApp("Surf", Group.BROWSER)
    private val apps = listOf(mail, maps, browser)
    private val actions = AppActions(
        open = { app, _ -> events += "open ${app.label}" },
        addToGrid = { events += "grid ${it.label}" },
        addToDock = { events += "dock ${it.label}" },
        remove = { events += "remove ${it.label}" },
        canPlace = { it.defaultGroup != Group.BROWSER },
    )

    private fun showHome(layout: HomeLayout) = rule.setContent {
        CalmTheme {
            HomeScreen(
                apps, layout, actions, now = 0, background = null,
                onSearch = { events += "search" }, onSettings = { events += "settings" },
                onClock = { events += "clock" },
            )
        }
    }

    private fun showSearch(shown: List<AppEntry> = apps) = rule.setContent {
        CalmTheme { SearchScreen(shown, HomeLayout(), actions, { events += "settings" }, { events += "close" }) }
    }

    private fun showSettings(rules: Rules) = rule.setContent {
        CalmTheme {
            SettingsScreen(
                apps, rules, { it.defaultGroup }, {}, {}, { app, group -> events += "${app.label} $group" },
                now = System.currentTimeMillis(), realNow = 0, onUndo = { events += "undo $it" },
                listOf("", "Read", ""), { index, text -> events += "idea $index $text" }, hasPhoto = false, { events += "photo" }, {}, { events += "home app" },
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
        showHome(HomeLayout())
        rule.onRoot().performTouchInput { swipeDown(startY = height * 0.4f, endY = height * 0.7f) }
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        rule.onRoot().performTouchInput { longClick(center) }
        assertEquals(listOf("search", "search", "settings"), events)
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

    @Test fun searchFiltersAndGoOpensTheFirstResult() {
        showSearch()
        rule.onNode(hasSetTextAction()).performTextInput("map")
        rule.onNodeWithText("Mail").assertDoesNotExist()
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

    @Test fun ideasCanBeWritten() {
        showSettings(Rules())
        rule.onNodeWithText("Read").performScrollTo().performTextReplacement("Call Ana")
        assertEquals(listOf("idea 1 Call Ana"), events)
    }

    @Test fun browsersCannotBePlacedOnTheHomeScreen() {
        showSearch()
        rule.onNodeWithContentDescription("Surf").performTouchInput { longClick() }
        rule.onNodeWithText("Add to home screen").assertDoesNotExist()
        rule.onNodeWithContentDescription("Mail").performTouchInput { longClick() }
        rule.onNodeWithText("Add to home screen").performClick()
        assertEquals(listOf("grid Mail"), events)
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
        rule.onNodeWithText("Maps will change from “Messaging” to “Always available”.").assertIsDisplayed()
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
        rule.onNodeWithText("Keep Calm Launcher").performClick()
        rule.onNodeWithText("Choose another home app").performClick()
        assertEquals(listOf("stay", "leave"), events)
    }
}
