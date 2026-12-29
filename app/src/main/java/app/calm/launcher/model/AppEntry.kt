package app.calm.launcher.model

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
) {
    val id: String = "$packageName/$activityName"
}

/** Every app with a launcher icon, and which of them opens from the clock. */
data class InstalledApps(
    val all: List<AppEntry> = emptyList(),
    val clock: AppEntry? = null,
)
