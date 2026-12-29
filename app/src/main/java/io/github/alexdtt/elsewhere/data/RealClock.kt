package io.github.alexdtt.elsewhere.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.edit

/**
 * Counts time that has really passed, so changing the phone's date or time makes no difference.
 * Android's own counter restarts with the phone. Time while it was switched off is not counted.
 */
class RealClock(
    private val context: Context,
    private val sinceStart: () -> Long = SystemClock::elapsedRealtime,
    private val startCount: () -> Int = { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0) },
) {
    private val prefs = context.getSharedPreferences("clock", Context.MODE_PRIVATE)

    fun now(): Long {
        val current = sinceStart()
        val starts = startCount()
        val last = prefs.getLong(LAST, current)
        val sameStart = prefs.getInt(STARTS, starts) == starts && current >= last
        val total = prefs.getLong(TOTAL, 0) + if (sameStart) current - last else current
        prefs.edit {
            putLong(TOTAL, total)
            putLong(LAST, current)
            putInt(STARTS, starts)
        }
        return total
    }

    private companion object {
        const val TOTAL = "total"
        const val LAST = "last"
        const val STARTS = "starts"
    }
}
