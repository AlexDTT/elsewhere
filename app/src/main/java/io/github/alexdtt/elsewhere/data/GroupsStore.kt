package io.github.alexdtt.elsewhere.data

import android.content.Context
import androidx.core.content.edit
import io.github.alexdtt.elsewhere.model.SearchGroups

/** Keeps the changed search groups on the phone. */
class GroupsStore(context: Context) : GroupsSource {
    private val prefs = context.getSharedPreferences("groups", Context.MODE_PRIVATE)

    override fun load() = SearchGroups.from(prefs.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap())

    override fun save(groups: SearchGroups) = prefs.edit {
        clear()
        groups.toTexts().forEach { (key, text) -> putString(key, text) }
    }
}
