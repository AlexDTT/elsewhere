package io.github.alexdtt.elsewhere.model

import androidx.compose.ui.graphics.ImageBitmap

/** An installed app as the launcher sees it. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap,
    val defaultGroup: Group,
    /** Phone and Settings can never be restricted, so there is always a way to call and a way out. */
    val isProtected: Boolean,
    val category: Category = Category.OTHER,
    /** Apps that came with the phone can't be uninstalled. */
    val canUninstall: Boolean = false,
    /** Surely not distracting, so the setup doesn't ask about it. */
    val isCalm: Boolean = false,
) {
    val id: String = "$packageName/$activityName"
}

/** Something an app offers to do right away, such as starting a new chat. */
data class Shortcut(val id: String, val label: String, val icon: ImageBitmap?)

const val SHORTCUT_COUNT = 4

/** Every app with a launcher icon, and which of them opens from the clock. */
data class InstalledApps(
    val all: List<AppEntry> = emptyList(),
    val clock: AppEntry? = null,
)
