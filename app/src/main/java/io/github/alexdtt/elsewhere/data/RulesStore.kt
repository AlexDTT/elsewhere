package io.github.alexdtt.elsewhere.data

import android.content.Context
import androidx.core.content.edit
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.Undo

/** Keeps the rules on the phone. Undos are stored as "value|time they end". */
class RulesStore(context: Context) : RulesSource {
    private val prefs = context.getSharedPreferences("rules", Context.MODE_PRIVATE)

    override fun load(): Rules {
        val stored = prefs.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
        val (undos, values) = stored.entries.partition { it.key.startsWith(UNDO) }
        return Rules(
            values.associate { it.key to it.value },
            undos.mapNotNull { (key, text) ->
                val until = text.split("|").getOrNull(1)?.toLongOrNull()
                until?.let { key.removePrefix(UNDO) to Undo(text.substringBefore("|"), it) }
            }.toMap(),
        )
    }

    override fun save(rules: Rules) = prefs.edit {
        clear()
        rules.values.forEach { (key, value) -> putString(key, value) }
        rules.undo.forEach { (key, undo) -> putString(UNDO + key, "${undo.value}|${undo.until}") }
    }

    private companion object {
        const val UNDO = "undo:"
    }
}
