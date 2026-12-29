package app.calm.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.calm.launcher.LauncherState
import app.calm.launcher.LauncherViewModel
import app.calm.launcher.Screen

/** Shows the current screen and passes what the user does on to the ViewModel. */
@Composable
fun LauncherScreen(
    state: LauncherState,
    viewModel: LauncherViewModel,
    onChoosePhoto: () -> Unit,
    onChooseLauncher: () -> Unit,
    onLeave: () -> Unit,
) = CalmTheme {
    // Kept while a question is on screen, so answering it returns to the same place in the list.
    val settingsList = remember(state.screen == Screen.Home) { LazyListState() }
    BackHandler { if (state.screen is Screen.Confirm) viewModel.show(Screen.Settings) else viewModel.showHome() } // On the home screen itself, Back does nothing.
    val actions = AppActions(
        open = viewModel::open,
        addToGrid = viewModel::addToGrid,
        addToDock = viewModel::addToDock,
        remove = viewModel::remove,
        canPlace = state::canPlace,
    )
    Backdrop(state.background, blurred = state.screen != Screen.Home) {
        AnimatedContent(
            state.screen,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f)) togetherWith fadeOut(tween(120))
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Home -> HomeScreen(
                    state.placeable, state.layout, actions, state.now, state.background,
                    onSearch = { viewModel.show(Screen.Search) },
                    onSettings = { viewModel.show(Screen.Settings) },
                    onClock = viewModel::openClock,
                )
                Screen.Search -> SearchScreen(
                    state.available, state.layout, actions,
                    onSettings = { viewModel.show(Screen.Settings) },
                    onClose = viewModel::showHome,
                )
                Screen.Settings -> SettingsScreen(
                    state.adjustable, state.rules, state::group,
                    onNight = viewModel::setNight,
                    onWindow = viewModel::setWindow,
                    onGroup = viewModel::setGroup,
                    now = state.now, realNow = state.realNow,
                    onUndo = viewModel::undoChange,
                    ideas = state.ideas,
                    onIdea = viewModel::setIdea,
                    hasPhoto = state.background?.isCustom == true,
                    onChoosePhoto = onChoosePhoto,
                    onRemovePhoto = viewModel::removePhoto,
                    onChooseLauncher = onChooseLauncher,
                    list = settingsList,
                )
                is Screen.Confirm -> ConfirmScreen(
                    screen.choice, screen.app, state.rules, state.minute,
                    onKeep = { viewModel.show(Screen.Settings) },
                    onChange = { viewModel.confirm(screen.choice) },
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
