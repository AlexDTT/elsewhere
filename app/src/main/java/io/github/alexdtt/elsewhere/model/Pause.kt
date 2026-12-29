package io.github.alexdtt.elsewhere.model

/** How often each distracting app was opened on one [day]. Older days are never kept. */
data class OpensToday(val day: String = "", val counts: Map<String, Int> = emptyMap()) {
    fun on(today: String) = if (day == today) this else OpensToday(today)

    fun of(packageName: String) = counts[packageName] ?: 0

    fun plusOne(packageName: String) = copy(counts = counts + (packageName to of(packageName) + 1))
}

const val IDEA_COUNT = 3
const val IDEA_LENGTH = 40
