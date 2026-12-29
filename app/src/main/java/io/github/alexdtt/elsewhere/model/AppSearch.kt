package io.github.alexdtt.elsewhere.model

import java.text.Normalizer

private val accents = Regex("\\p{Mn}+")
private val separators = Regex("[^\\p{L}\\p{N}]+")

private fun String.simplified() =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(accents, "").lowercase().trim()

/** Matches ignoring case and accents. Names starting with the query come first, then later words, then the rest. */
fun <T> searchByLabel(items: List<T>, query: String, label: (T) -> String): List<T> {
    val wanted = query.simplified()
    if (wanted.isEmpty()) return items
    return items.mapNotNull { item ->
        val name = label(item).simplified()
        val rank = when {
            name.startsWith(wanted) -> 0
            name.split(separators).any { it.startsWith(wanted) } -> 1
            wanted in name -> 2
            else -> return@mapNotNull null
        }
        rank to item
    }.sortedBy { it.first }.map { it.second }
}
