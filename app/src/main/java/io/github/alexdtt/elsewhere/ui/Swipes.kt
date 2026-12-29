package io.github.alexdtt.elsewhere.ui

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

/** Swiping up or down does [action]. [onDrag] follows the finger, and gets null if it went back or not far enough. */
@Composable
fun Modifier.swipeUpOrDown(onDrag: Drag, action: () -> Unit): Modifier = swipe(rememberSwipe(onDrag, action)) { abs(it) }

/** Swiping down does [action], but a list inside scrolls back to its top first, in a swipe of its own. */
@Composable
fun Modifier.pullDown(onDrag: Drag, action: () -> Unit): Modifier {
    val swipe = rememberSwipe(onDrag, action)
    val list = remember(swipe) { PullDown(swipe) }
    return nestedScroll(list).swipe(swipe) { it }
}

private class Swipe(val needed: Float, val move: (Float) -> Unit, val done: () -> Unit, val back: () -> Unit) {
    fun end(length: Float) = if (length > needed) done() else back()
}

@Composable
private fun rememberSwipe(onDrag: Drag, action: () -> Unit): Swipe {
    val drag by rememberUpdatedState(onDrag)
    val currentAction by rememberUpdatedState(action)
    val needed = with(LocalDensity.current) { SwipeDistance.toPx() }
    return remember(needed) { Swipe(needed, { drag(it) }, { currentAction() }, { drag(null) }) }
}

private fun Modifier.swipe(swipe: Swipe, length: (Float) -> Float) = pointerInput(swipe) {
    var distance = 0f
    detectVerticalDragGestures(
        onDragStart = { distance = 0f },
        onDragEnd = { swipe.end(length(distance)) },
        onDragCancel = swipe.back,
    ) { _, amount ->
        distance += amount
        swipe.move(distance)
    }
}

/** Follows swipes on a list, and counts only those where the list itself had nowhere to go. */
private class PullDown(private val swipe: Swipe) : NestedScrollConnection {
    private var distance = 0f
    private var listMoved = false

    /** Moving the finger back up undoes the pull before the list scrolls. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || distance <= 0f || available.y >= 0f) return Offset.Zero
        val used = available.y.coerceAtLeast(-distance)
        pull(used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (consumed.y != 0f) listMoved = true
        if (listMoved || available.y <= 0f) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    private fun pull(amount: Float) {
        distance += amount
        swipe.move(distance)
    }

    /** Called when the finger lifts. */
    override suspend fun onPreFling(available: Velocity): Velocity {
        val pulled = distance
        distance = 0f
        listMoved = false
        if (pulled <= 0f) return Velocity.Zero
        swipe.end(pulled)
        return available
    }
}
