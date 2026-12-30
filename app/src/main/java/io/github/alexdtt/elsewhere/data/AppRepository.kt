package io.github.alexdtt.elsewhere.data

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.telecom.TelecomManager
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.InstalledApps
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SHORTCUT_COUNT
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.isCalmApp

/** Reads and opens the installed apps through Android's launcher API. */
class AppRepository(private val context: Context) : AppSource {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val user = Process.myUserHandle()
    private val iconSize = (ICON_DP * context.resources.displayMetrics.density).toInt()

    override fun load(): InstalledApps {
        val browsers = browsers()
        val essential = setOf("com.android.settings", context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage)
        val apps = launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map {
                val name = it.componentName.packageName
                val isSystemApp = it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
                val category = Category.of(name, it.applicationInfo.category, isSystemApp)
                AppEntry(
                    label = it.label.toString(),
                    packageName = name,
                    activityName = it.componentName.className,
                    icon = renderIcon(it.getIcon(0), iconSize),
                    defaultGroup = Rules.defaultGroup(name, name in browsers),
                    isProtected = name in essential,
                    category = category,
                    canUninstall = !isSystemApp,
                    isCalm = isCalmApp(name, category, it.applicationInfo.category),
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        // Drawing the icons leaves every app's original artwork behind. The launcher then sits idle, so
        // without this it could stay in memory for hours.
        Runtime.getRuntime().gc()
        return InstalledApps(apps, clock = apps.handling(Intent(AlarmClock.ACTION_SHOW_ALARMS)))
    }

    /** The user's default app for [intent], or else the first one that can handle it. */
    private fun List<AppEntry>.handling(intent: Intent): AppEntry? {
        val packages = context.packageManager
        val candidates = listOfNotNull(packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)) +
            packages.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return candidates.firstNotNullOfOrNull { found -> find { it.packageName == found.activityInfo.packageName } }
    }

    /** Apps that call themselves a browser. Asking who can open web links also finds apps that aren't one. */
    private fun browsers(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
        return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapTo(HashSet()) { it.activityInfo.packageName }
    }

    /** Opens the app growing out of [from]. Returns false if the app was removed or disabled in the meantime. */
    fun open(app: AppEntry, from: Rect?, animation: Bundle?) =
        works { launcherApps.startMainActivity(app.component, user, from, animation) }

    fun openShortcut(app: AppEntry, shortcut: Shortcut, from: Rect?, animation: Bundle?) =
        works { launcherApps.startShortcut(app.packageName, shortcut.id, from, animation, user) }

    /** Android's own page about the app, for notifications, storage and permissions. */
    fun openInfo(app: AppEntry) = works { launcherApps.startAppDetailsActivity(app.component, user, null, null) }

    /** Android asks before it removes the app. */
    fun uninstall(app: AppEntry) = works {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Android has no official way to do this, so a phone may ignore it. */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun openNotifications() {
        try {
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel")
                .invoke(context.getSystemService("statusbar"))
        } catch (_: ReflectiveOperationException) {
            // Then swiping down does nothing.
        } catch (_: RuntimeException) {
            // The same.
        }
    }

    private val AppEntry.component get() = ComponentName(packageName, activityName)

    private fun works(action: () -> Unit) = try {
        action()
        true
    } catch (_: RuntimeException) {
        false
    }

    override fun shortcuts(app: AppEntry): List<Shortcut> = try {
        val query = LauncherApps.ShortcutQuery().setActivity(app.component)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        val found = if (launcherApps.hasShortcutHostPermission()) launcherApps.getShortcuts(query, user).orEmpty() else emptyList()
        found.filter { it.isEnabled }
            .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
            .take(SHORTCUT_COUNT)
            .map {
                val icon = launcherApps.getShortcutIconDrawable(it, context.resources.displayMetrics.densityDpi)
                Shortcut(it.id, (it.shortLabel ?: it.longLabel ?: "").toString(), icon?.let { drawable -> renderIcon(drawable, iconSize / 2) })
            }
            .filter { it.label.isNotBlank() }
    } catch (_: RuntimeException) {
        emptyList() // For example while the phone is still unlocking.
    }

    override fun observe(onChange: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(name: String, user: UserHandle) = onChange()
            override fun onPackageRemoved(name: String, user: UserHandle) = onChange()
            override fun onPackageChanged(name: String, user: UserHandle) = onChange()
            override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return { launcherApps.unregisterCallback(callback) }
    }

    private companion object {
        const val ICON_DP = 60
    }
}
