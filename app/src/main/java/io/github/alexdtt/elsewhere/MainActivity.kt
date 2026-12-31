package io.github.alexdtt.elsewhere

import android.app.ActivityOptions
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.alexdtt.elsewhere.data.AppRepository
import io.github.alexdtt.elsewhere.data.BackgroundStore
import io.github.alexdtt.elsewhere.data.BackupStore
import io.github.alexdtt.elsewhere.data.GroupsStore
import io.github.alexdtt.elsewhere.data.HomeStore
import io.github.alexdtt.elsewhere.data.PauseStore
import io.github.alexdtt.elsewhere.data.RealClock
import io.github.alexdtt.elsewhere.data.RulesStore
import io.github.alexdtt.elsewhere.data.SetupStore
import io.github.alexdtt.elsewhere.data.WidgetRepository
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.ui.LauncherScreen
import kotlinx.coroutines.launch

/** Connects the ViewModel to Android: opening apps, the photo picker and system settings. */
class MainActivity : ComponentActivity() {
    private val repository by lazy { AppRepository(applicationContext) }
    private val widgets by lazy { WidgetRepository(applicationContext) }
    private val realClock by lazy { RealClock(applicationContext) }
    private val viewModel by viewModels<LauncherViewModel> {
        viewModelFactory {
            initializer {
                LauncherViewModel(
                    repository, HomeStore(applicationContext), RulesStore(applicationContext), BackgroundStore(applicationContext),
                    PauseStore(applicationContext), SetupStore(applicationContext), BackupStore(applicationContext),
                    GroupsStore(applicationContext), widgets,
                    realTime = realClock::now,
                )
            }
        }
    }

    /** Android's own photo picker: the launcher only ever sees the one photo that is chosen. */
    private val photoPicker = registerForActivityResult(PickVisualMedia()) { uri -> uri?.let(viewModel::choosePhoto) }

    /** Android's own file screens, for the one file that is picked. */
    private val savePicker = registerForActivityResult(CreateDocument("application/json")) { uri -> uri?.let { viewModel.saveSetup("$it") } }
    private val filePicker = registerForActivityResult(OpenDocument()) { uri -> uri?.let { viewModel.readSetup("$it") } }

    private val widgetQuestion = registerForActivityResult(StartActivityForResult()) { viewModel.widgetAllowed(it.resultCode == RESULT_OK) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(transparent, transparent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.keepTime() }
                viewModel.events.collect(::handle)
            }
        }
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            LauncherScreen(
                state, viewModel,
                onChoosePhoto = { photoPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                onChooseLauncher = { if (isHomeApp()) viewModel.show(Screen.Leave) else openHomeSettings() },
                onLeave = ::openHomeSettings,
                isHomeApp = ::isHomeApp,
                onSaveSetup = { savePicker.launch("elsewhere-setup.json") },
                onRestoreSetup = { filePicker.launch(arrayOf("*/*")) },
                widgetView = widgets::view,
            )
        }
    }

    private fun openHomeSettings() = startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Choosing this launcher for the first time needs no second thought, only leaving it does. */
    private fun isHomeApp() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** Pressing Home while already on the launcher arrives here. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.showHome()
    }

    override fun onStart() {
        super.onStart()
        widgets.listen(true)
    }

    /** Android's widget system only answers here. */
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WIDGET_SETUP) viewModel.widgetSetUp(resultCode == RESULT_OK)
    }

    /** Coming back always shows the home screen, not an old search or a wait that ran out unseen. */
    override fun onStop() {
        viewModel.showHome()
        widgets.listen(false)
        super.onStop()
    }

    override fun onDestroy() {
        widgets.forgetViews()
        super.onDestroy()
    }

    private fun handle(event: Event) = when (event) {
        is Event.Message -> toast(event.text)
        is Event.Open -> check(repository.open(event.app, event.from, growingFrom(event.from)))
        is Event.OpenShortcut -> check(repository.openShortcut(event.app, event.shortcut, event.from, growingFrom(event.from)))
        is Event.Wallpaper -> openWallpaper(event.picture)
        is Event.Page -> openPage(event.address)
        Event.ChooseHome -> if (isHomeApp()) Unit else openHomeSettings()
        is Event.Info -> check(repository.openInfo(event.app))
        is Event.Uninstall -> check(repository.uninstall(event.app))
        is Event.AskForWidget -> askForWidget(event.widget)
        is Event.SetUpWidget -> if (widgets.openSetup(this, event.widget, WIDGET_SETUP)) Unit else widgetFailed()
        Event.Notifications -> repository.openNotifications()
    }

    private fun askForWidget(widget: HomeWidget) = try {
        widgetQuestion.launch(widgets.question(widget))
    } catch (_: ActivityNotFoundException) {
        widgetFailed()
    }

    private fun widgetFailed() {
        viewModel.widgetSetUp(false)
        toast(R.string.cannot_add_widget)
    }

    private fun openPage(address: String) = try {
        startActivity(Intent(Intent.ACTION_VIEW, address.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        toast(R.string.cannot_open_page)
    }

    /** Android shows the picture and asks before setting it, so this needs no permission. */
    private fun openWallpaper(picture: Uri) {
        for (action in listOf(WallpaperManager.ACTION_CROP_AND_SET_WALLPAPER, Intent.ACTION_ATTACH_DATA)) {
            val intent = Intent(action).setDataAndType(picture, "image/jpeg").putExtra("mimeType", "image/jpeg")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                return startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue // Some phones keep this screen to themselves.
            }
        }
        toast(R.string.cannot_set_wallpaper)
    }

    private fun check(opened: Boolean) {
        if (!opened) toast(R.string.cannot_open)
    }

    private fun growingFrom(place: Rect?) = place?.let {
        ActivityOptions.makeScaleUpAnimation(window.decorView, it.left, it.top, it.width(), it.height()).toBundle()
    }

    private fun toast(@StringRes message: Int) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private companion object {
        const val WIDGET_SETUP = 71
    }
}
