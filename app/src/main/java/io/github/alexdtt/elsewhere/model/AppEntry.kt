package io.github.alexdtt.elsewhere.model

import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap

/** Where an app outside the user's own space lives. [number] stays the same after a restart. */
data class Profile(val user: UserHandle, val number: Long, val label: String)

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
    /** Null for the user's own apps. Work apps live in a profile of their own. */
    val profile: Profile? = null,
) {
    val id: String = "$packageName/$activityName" + if (profile == null) "" else "@${profile.number}"

    /** What a screen reader says. Android's name for a work app tells it apart from the user's own one. */
    val spoken get() = profile?.label ?: label
}

/** Something an app offers to do right away, such as starting a new chat. */
data class Shortcut(val id: String, val label: String, val icon: ImageBitmap?)

const val SHORTCUT_COUNT = 4

/** Every app with a launcher icon, and which of them opens from the clock. */
data class InstalledApps(
    val all: List<AppEntry> = emptyList(),
    val clock: AppEntry? = null,
)
