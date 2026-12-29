package app.calm.launcher.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private val SwipeDistance = 48.dp

fun Modifier.swipeUpOrDown(action: () -> Unit) = swipe(action) { abs(it) }

/** Swiping down does [action], but a list inside scrolls back to its top first, in a swipe of its own. */
@Composable
fun Modifier.pullDown(action: () -> Unit): Modifier {
    val currentAction by rememberUpdatedState(action)
    val close = remember { { currentAction() } }
    val needed = with(LocalDensity.current) { SwipeDistance.toPx() }
    val list = remember(needed) { PullDown(needed, close) }
    return nestedScroll(list).swipe(close) { it }
}

private fun Modifier.swipe(action: () -> Unit, length: (Float) -> Float) = pointerInput(action) {
    var distance = 0f
    detectVerticalDragGestures(
        onDragStart = { distance = 0f },
        onDragEnd = { if (length(distance) > SwipeDistance.toPx()) action() },
    ) { _, amount -> distance += amount }
}

/** Follows swipes on a list, and counts only those where the list itself had nowhere to go. */
private class PullDown(private val needed: Float, private val action: () -> Unit) : NestedScrollConnection {
    private var distance = 0f
    private var listMoved = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            if (consumed.y != 0f) listMoved = true
            distance += available.y
        }
        return Offset.Zero
    }

    /** Called when the finger lifts. */
    override suspend fun onPreFling(available: Velocity): Velocity {
        val pulled = !listMoved && distance > needed
        distance = 0f
        listMoved = false
        if (pulled) action()
        return Velocity.Zero
    }
}
