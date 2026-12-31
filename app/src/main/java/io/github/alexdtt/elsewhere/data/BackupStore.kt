package io.github.alexdtt.elsewhere.data

import android.content.Context
import androidx.core.net.toUri
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import java.io.IOException
import java.io.InputStream
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Writes the setup to a file the user picked, and reads it back. Android only gives access to that one file. */
class BackupStore(private val context: Context) : BackupSource {
    override fun write(file: String, saved: SavedSetup) = works {
        val json = JSONObject()
            .put(FORMAT, 1)
            .put(DOCK, JSONArray(saved.layout.dock))
            .put(GRID, JSONArray(saved.layout.grid))
            .put(LOOK, JSONObject(saved.layout.look.toTexts()))
            .put(RULES, JSONObject(saved.rules.values))
            .put(IDEAS, JSONArray(saved.ideas))
            .put(GROUPS, JSONObject(saved.groups.toTexts()))
        context.contentResolver.openOutputStream(file.toUri(), "wt")?.use { it.write(json.toString(2).toByteArray()) }
    } != null

    override fun read(file: String): SavedSetup? = works {
        val bytes = context.contentResolver.openInputStream(file.toUri())?.use {
            it.readUpTo(MAX_SIZE + 1)
        }
        if (bytes == null || bytes.size > MAX_SIZE) return@works null
        val json = JSONObject(String(bytes))
        if (json.getInt(FORMAT) != 1) return@works null
        val rules = json.getJSONObject(RULES)
        SavedSetup(
            HomeLayout(
                json.getJSONArray(DOCK).texts(), json.getJSONArray(GRID).texts(),
                HomeLook.from(json.optJSONObject(LOOK)?.texts().orEmpty()), // Older files have none.
            ),
            Rules(rules.texts()),
            json.getJSONArray(IDEAS).texts(),
            SearchGroups.from(json.optJSONObject(GROUPS)?.texts().orEmpty()), // Nor these.
        ).checked()
    }

    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val bytes = ByteArray(limit)
        var size = 0
        while (size < limit) {
            val count = read(bytes, size, limit - size)
            if (count < 0) break
            size += count
        }
        return bytes.copyOf(size)
    }

    private fun JSONArray.texts() = List(length(), ::getString)

    private fun JSONObject.texts() = keys().asSequence().associateWith(::getString)

    private fun <T> works(action: () -> T?): T? = try {
        action()
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        const val FORMAT = "elsewhere"
        const val DOCK = "dock"
        const val GRID = "grid"
        const val LOOK = "look"
        const val RULES = "rules"
        const val IDEAS = "ideas"
        const val GROUPS = "groups"
        const val MAX_SIZE = 200_000
    }
}
