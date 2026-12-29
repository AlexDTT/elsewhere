package io.github.alexdtt.elsewhere.data

import android.content.Context
import androidx.core.content.edit
import io.github.alexdtt.elsewhere.model.IDEA_COUNT
import io.github.alexdtt.elsewhere.model.OpensToday

/** Keeps what the wait screen shows: the user's own ideas and today's open counts. */
class PauseStore(context: Context) : PauseSource {
    private val ideas = context.getSharedPreferences("ideas", Context.MODE_PRIVATE)
    private val opens = context.getSharedPreferences("opens", Context.MODE_PRIVATE)

    override fun loadIdeas() = List(IDEA_COUNT) { ideas.getString("$it", "").orEmpty() }

    override fun saveIdeas(ideas: List<String>) = this.ideas.edit { ideas.forEachIndexed { i, idea -> putString("$i", idea) } }

    override fun loadOpens() = OpensToday(
        opens.getString(DAY, "").orEmpty(),
        opens.all.mapNotNull { (name, count) -> (count as? Int)?.let { name to it } }.toMap(),
    )

    override fun saveOpens(opens: OpensToday) = this.opens.edit {
        clear()
        putString(DAY, opens.day)
        opens.counts.forEach { (name, count) -> putInt(name, count) }
    }

    private companion object {
        const val DAY = "day"
    }
}
