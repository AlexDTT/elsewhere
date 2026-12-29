package io.github.alexdtt.elsewhere.data

import android.content.Context
import androidx.core.content.edit
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.SetupStep

/** Remembers how far the setup got, so it continues there. */
class SetupStore(private val context: Context) : SetupSource {
    private val prefs = context.getSharedPreferences("setup", Context.MODE_PRIVATE)

    override fun load(): Setup? {
        // Launchers from before there was a setup already have a home screen, and never see it.
        if (!prefs.contains(STEP)) return if (HomeStore(context).isSaved()) null.also(::save) else Setup().also(::save)
        val step = SetupStep.entries.find { it.name == prefs.getString(STEP, null) } ?: return null
        return Setup(
            step,
            prefs.all.filterKeys { it.startsWith(APP) }.mapNotNull { (key, name) ->
                Group.entries.find { it.name == name }?.let { key.removePrefix(APP) to it }
            }.toMap(),
            prefs.getString(NIGHT, null)?.let(Hours::parse) ?: Setup().night,
            prefs.getBoolean(HIDES, true),
            prefs.getString(WINDOW, null)?.let(Hours::parse) ?: Setup().window,
        )
    }

    override fun save(setup: Setup?) = prefs.edit {
        clear()
        putString(STEP, setup?.step?.name ?: DONE)
        if (setup == null) return@edit
        putString(NIGHT, setup.night.toString())
        putBoolean(HIDES, setup.hidesAtNight)
        putString(WINDOW, setup.window.toString())
        setup.changed.forEach { (name, group) -> putString(APP + name, group.name) }
    }

    private companion object {
        const val STEP = "step"
        const val DONE = "DONE"
        const val NIGHT = "night"
        const val HIDES = "hides"
        const val WINDOW = "window"
        const val APP = "app:"
    }
}
