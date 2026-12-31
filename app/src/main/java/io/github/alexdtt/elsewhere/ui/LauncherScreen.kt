package io.github.alexdtt.elsewhere.ui

import android.content.Context
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import io.github.alexdtt.elsewhere.LauncherState
import io.github.alexdtt.elsewhere.LauncherViewModel
import io.github.alexdtt.elsewhere.Screen
import io.github.alexdtt.elsewhere.model.Setup
import kotlin.math.max
import kotlinx.coroutines.delay

/** Shows the current screen and passes what the user does on to the ViewModel. */
@Composable
fun LauncherScreen(
    state: LauncherState,
    viewModel: LauncherViewModel,
    onChoosePhoto: () -> Unit,
    onChooseLauncher: () -> Unit,
    onLeave: () -> Unit,
    isHomeApp: () -> Boolean,
    onSaveSetup: () -> Unit,
    onRestoreSetup: () -> Unit,
    /** Creates what Android shows for the widget with a number. */
    widgetView: (Context, Int) -> View,
) = CalmTheme {
    // Kept while a question is on screen, so answering it returns to the same place in the list.
    val settingsList = remember(state.screen == Screen.Home) { LazyListState() }
    BackHandler {
        when (state.screen) {
            is Screen.Confirm, is Screen.Restore -> viewModel.show(Screen.Settings)
            Screen.Setup -> viewModel.setupBack()
            Screen.Widgets(forSearch = true) -> viewModel.show(Screen.Search)
            Screen.Clock(fromSettings = true) -> viewModel.show(Screen.Settings)
            else -> viewModel.showHome() // On the home screen itself, Back does nothing.
        }
    }
    val actions = AppActions(
        open = viewModel::open,
        addToGrid = viewModel::addToGrid,
        addToDock = viewModel::addToDock,
        remove = viewModel::remove,
        canPlace = state::canPlace,
        shortcuts = viewModel::shortcuts,
        openShortcut = viewModel::openShortcut,
        info = viewModel::openInfo,
        uninstall = viewModel::uninstall,
        move = viewModel::move,
    )
    val widgets = HomeWidgets(
        shown = state.widgets,
        ready = state.readyWidgets,
        view = widgetView,
        addAgain = viewModel::addWidgetAgain,
        resize = viewModel::resizeWidget,
        remove = viewModel::removeWidget,
    )
    val reveal = rememberReveal()
    // Search lies over the home screen, so both count as one place here.
    val place = if (state.screen == Screen.Search) Screen.Home else state.screen
    val covered by animateFloatAsState(if (place == Screen.Home) 0f else 1f, tween(260), label = "blur")
    // Coming back from another screen shows the home screen, not the search it may have been opened from.
    LaunchedEffect(place) {
        if (state.screen == Screen.Search) return@LaunchedEffect
        if (place != Screen.Home) delay(300) // Until the other screen covers it.
        reveal.jump(0f)
    }
    Backdrop(state.background, blur = { max(reveal.progress, covered) }) {
        AnimatedContent(
            place,
            transitionSpec = {
                val time = if (targetState is Screen.Wait) 420 else 240 // The wait arrives calmly.
                (fadeIn(tween(time)) + scaleIn(tween(time), initialScale = 0.96f)) togetherWith fadeOut(tween(140))
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Home, Screen.Search -> HomeWithSearch(
                    reveal,
                    // While another screen comes in, whatever was here stays as it is.
                    searching = if (place == Screen.Home) state.screen == Screen.Search else reveal.progress > 0.5f,
                    home = { onDrag ->
                        HomeScreen(
                            state.placeable, state.layout, actions, state.now, state.background,
                            onSearch = { viewModel.show(Screen.Search) },
                            onSettings = { viewModel.show(Screen.Settings) },
                            onClock = viewModel::openClock,
                            onNotifications = viewModel::openNotifications,
                            onDrag = onDrag,
                            widgets = widgets.copy(add = { viewModel.show(Screen.Widgets()) }, move = viewModel::moveWidget),
                            onCustomiseClock = { viewModel.show(Screen.Clock()) },
                            onPlaceClock = { height, side -> viewModel.changeLook { copy(height = height, side = side) } },
                        )
                    },
                    search = { onDrag ->
                        SearchScreen(
                            state.available, state.layout, actions, state.groups,
                            onSettings = { viewModel.show(Screen.Settings) },
                            onClose = viewModel::showHome,
                            onMove = viewModel::moveToGroup,
                            onRename = viewModel::renameGroup,
                            widgets = widgets.copy(
                                add = { viewModel.show(Screen.Widgets(forSearch = true)) },
                            ),
                            onPlace = viewModel::moveInSearch,
                            onResize = viewModel::resizeGroup,
                            isOpen = state.screen == Screen.Search,
                            onDrag = onDrag,
                        )
                    },
                )
                Screen.Setup -> SetupScreen(
                    // Kept while the home screen comes in.
                    remember { mutableStateOf(Setup()) }.apply { state.setup?.let { value = it } }.value,
                    state.adjustable, state.ideas, isHomeApp,
                    SetupActions(
                        next = viewModel::setupNext,
                        select = viewModel::setupSelect,
                        group = viewModel::setupGroup,
                        night = viewModel::setupNight,
                        hides = viewModel::setupHides,
                        idea = viewModel::setIdea,
                        restore = onRestoreSetup,
                        finish = { chooseHome -> viewModel.finishSetup(); if (chooseHome) onLeave() },
                    ),
                )
                Screen.Settings -> SettingsScreen(
                    state.adjustable, state.rules, state::group,
                    onNight = viewModel::setNight,
                    onWindow = viewModel::setWindow,
                    onHasWindow = viewModel::setHasWindow,
                    onGroup = viewModel::setGroup,
                    now = state.now, realNow = state.realNow,
                    onUndo = viewModel::undoChange,
                    ideas = state.ideas,
                    onIdea = viewModel::setIdea,
                    startsTyping = state.groups.startsTyping,
                    onStartsTyping = viewModel::setStartsTyping,
                    showsNames = state.groups.showsNames,
                    onShowsNames = viewModel::setShowsNames,
                    showsAppNames = state.layout.look.showsAppNames,
                    onShowsAppNames = { on -> viewModel.changeLook { copy(showsAppNames = on) } },
                    onCustomiseClock = { viewModel.show(Screen.Clock(fromSettings = true)) },
                    hasPhoto = state.background?.isCustom == true,
                    onChoosePhoto = onChoosePhoto,
                    onRemovePhoto = viewModel::removePhoto,
                    onWallpaper = viewModel::useAsWallpaper,
                    onChooseLauncher = onChooseLauncher,
                    onSaveSetup = onSaveSetup,
                    onRestoreSetup = onRestoreSetup,
                    onPage = viewModel::openPage,
                    list = settingsList,
                )
                is Screen.Widgets -> WidgetsScreen(state.installed.all, state.allowedKinds, viewModel::widgetPreview, viewModel::addWidget)
                is Screen.Clock -> ClockScreen(state.now, state.layout.look, state.background, viewModel::changeLook)
                is Screen.Confirm -> ConfirmScreen(
                    screen.choice, screen.app, state.rules, state.minute,
                    onKeep = { viewModel.show(Screen.Settings) },
                    onChange = { viewModel.confirm(screen.choice) },
                )
                is Screen.Restore -> RestoreScreen(
                    state.rules, state.minute,
                    onKeep = { viewModel.show(Screen.Settings) },
                    onRestore = { viewModel.restore(screen.saved) },
                )
                Screen.Leave -> LeaveScreen(onStay = viewModel::showHome, onLeave = onLeave)
                is Screen.Wait -> WaitScreen(
                    screen.app,
                    opensToday = state.opens.of(screen.app.packageName),
                    idea = screen.idea,
                    onOpen = { viewModel.openAfterWait(screen.app) },
                    onCancel = viewModel::showHome,
                )
            }
        }
    }
}
