package io.github.alexdtt.elsewhere.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Follows a swipe. Gets how far the finger moved, or null once it lifted. */
typealias Drag = (Float?) -> Unit

/** How far the finger moves to show search completely. */
private val Travel = 260.dp

/** How far search is away from its place at first. */
private val Shift = 56.dp

/** How much of search is showing, from 0 to 1. It follows the finger and then settles by itself. */
class Reveal(private val scope: CoroutineScope, private val travel: Float) {
    var progress by mutableFloatStateOf(0f)
        private set

    /** 1 when search comes from or leaves towards the bottom, -1 for the top. It always moves the way the finger does. */
    var side = 1f
        private set

    private var settling: Job? = null

    fun open(distance: Float) {
        if (distance != 0f) side = -sign(distance)
        follow(abs(distance) / travel)
    }

    fun close(distance: Float) {
        side = 1f
        follow(1 - distance.coerceAtLeast(0f) / travel)
    }

    fun settle(target: Float) {
        settling?.cancel()
        settling = scope.launch {
            animate(progress, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.002f)) { value, _ ->
                progress = value.coerceIn(0f, 1f)
            }
        }
    }

    fun jump(target: Float) = follow(target)

    private fun follow(value: Float) {
        settling?.cancel()
        progress = value.coerceIn(0f, 1f)
    }
}

@Composable
fun rememberReveal(): Reveal {
    val scope = rememberCoroutineScope()
    val travel = with(LocalDensity.current) { Travel.toPx() }
    return remember(scope, travel) { Reveal(scope, travel) }
}

/** The home screen, with search coming in over it. Only drawing changes while the finger moves. */
@Composable
fun HomeWithSearch(reveal: Reveal, searching: Boolean, home: @Composable (Drag) -> Unit, search: @Composable (Drag) -> Unit) {
    LaunchedEffect(searching) { reveal.settle(if (searching) 1f else 0f) }
    val searchVisible by remember(reveal) { derivedStateOf { reveal.progress > 0f } }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.graphicsLayer {
                // Gone before search is easy to see, so the two never look mixed.
                alpha = (1 - 2.5f * reveal.progress).coerceAtLeast(0f)
                scaleX = 1 - 0.06f * reveal.progress
                scaleY = scaleX
            }.then(if (searching) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            home { distance -> if (distance == null) reveal.settle(0f) else reveal.open(distance) }
        }
        // The screen in use lies on top, so a quick tap never lands on the one that is leaving.
        if (searching || searchVisible) Box(
            Modifier.zIndex(if (searching) 1f else -1f).graphicsLayer {
                alpha = ((reveal.progress - 0.25f) / 0.75f).coerceAtLeast(0f)
                translationY = (1 - reveal.progress) * Shift.toPx() * reveal.side
            }.then(if (searching) Modifier else Modifier.clearAndSetSemantics {}),
        ) {
            search { distance -> if (distance == null) reveal.settle(1f) else reveal.close(distance) }
        }
    }
}
