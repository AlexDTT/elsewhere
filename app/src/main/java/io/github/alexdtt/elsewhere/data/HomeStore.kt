package io.github.alexdtt.elsewhere.data

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.telecom.TelecomManager
import androidx.core.content.edit
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook

/** Keeps the home screen layout on the phone. */
class HomeStore(private val context: Context) : LayoutSource {
    private val prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE)

    override fun load(apps: List<AppEntry>): HomeLayout {
        if (!prefs.contains(DOCK)) return defaults(apps).also(::save)
        return HomeLayout(read(DOCK), read(GRID), loadLook())
    }

    override fun loadLook() = HomeLook.from(prefs.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap())

    fun isSaved() = prefs.contains(DOCK)

    override fun save(layout: HomeLayout) = prefs.edit {
        putString(DOCK, layout.dock.joinToString("\n"))
        putString(GRID, layout.grid.joinToString("\n"))
        layout.look.toTexts().forEach(::putString)
    }

    private fun read(key: String) = prefs.getString(key, "").orEmpty().lines().filter { it.isNotEmpty() }

    private fun defaults(apps: List<AppEntry>): HomeLayout {
        val packages = context.packageManager
        val dialer = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        val camera = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).resolveActivity(packages)?.packageName
        fun find(vararg names: String?) =
            names.firstNotNullOfOrNull { name -> apps.find { it.packageName == name } }?.id
        return HomeLayout(
            dock = listOfNotNull(
                find(dialer, "com.google.android.dialer"),
                find("com.whatsapp"),
                find("com.waze", "com.google.android.apps.maps"),
                find(camera, "com.oplus.camera", "com.oppo.camera"),
            ).distinct(),
        )
    }

    private companion object {
        const val DOCK = "dock"
        const val GRID = "grid"
    }
}
