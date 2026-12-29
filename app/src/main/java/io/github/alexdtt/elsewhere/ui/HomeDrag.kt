package io.github.alexdtt.elsewhere.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.HomeLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Where an app would land: right [before] another one, or last. */
data class Spot(val inDock: Boolean, val before: String?)

/**
 * An icon on its way to another place. It is followed by the whole home screen, not by the icon itself, because
 * the icon leaves its old place as soon as the others make room for it.
 */
class HomeDrag(private val scope: CoroutineScope, private val iconMiddle: Float) {
    /** The app being moved. Null while nothing is. */
    var app by mutableStateOf<AppEntry?>(null)
        private set
    var spot by mutableStateOf<Spot?>(null)
        private set

    /** The middle of the floating icon. */
    val position = Animatable(Offset.Zero, Offset.VectorConverter)

    /** Where things are on the home screen, without the movement they make to get there. */
    val places = HashMap<String, Rect>()
    var grid = Rect.Zero
    var dock = Rect.Zero
    var rowHeight = 0

    private var held: AppEntry? = null
    private var grip = Offset.Zero
    private var settling = false

    fun hold(app: AppEntry) {
        if (!settling) held = app
    }

    /** Follows one touch, which only becomes a move after an icon was held. */
    suspend fun follow(input: PointerInputScope, spotAt: (AppEntry, Offset) -> Spot, onDrop: (AppEntry, Spot) -> Unit) =
        input.awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (settling) return@awaitEachGesture
            held = null
            app = null
            var from: Offset? = null
            while (true) {
                // Before the icons get it, so nothing else reacts to the same movement.
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id }
                if (change == null || !change.pressed) break
                val holding = held ?: continue
                val start = from ?: change.position.also { from = it }
                if (app == null) {
                    if ((change.position - start).getDistance() < viewConfiguration.touchSlop) continue
                    grip = places[holding.id]?.let { Offset(it.center.x, it.top + minOf(it.height / 2, iconMiddle)) - start } ?: Offset.Zero
                    app = holding
                }
                change.consume()
                val middle = change.position + grip
                scope.launch { position.snapTo(middle) }
                spot = spotAt(holding, middle)
            }
            held = null
            val moved = app
            val landing = spot
            if (moved == null || landing == null) return@awaitEachGesture reset()
            settling = true
            onDrop(moved, landing)
            scope.launch {
                try {
                    places[moved.id]?.let {
                        position.animateTo(Offset(it.center.x, it.top + minOf(it.height / 2, iconMiddle)), spring(stiffness = Spring.StiffnessMediumLow))
                    }
                } finally {
                    settling = false
                    reset()
                }
            }
        }

    /** The others are the apps shown in the grid and dock, without the one being moved. */
    fun spotAt(point: Offset, gridOthers: List<String>, dockOthers: List<String>): Spot {
        if (dock != Rect.Zero && point.y > dock.top - iconMiddle / 2) {
            val room = dockOthers.size + 1
            val index = ((point.x - dock.left) / (dock.width / room)).toInt().coerceIn(0, dockOthers.size)
            return Spot(inDock = true, dockOthers.getOrNull(index))
        }
        val column = ((point.x - grid.left) / (grid.width / HomeLayout.COLUMNS)).toInt().coerceIn(0, HomeLayout.COLUMNS - 1)
        val row = if (rowHeight == 0) 0 else ((point.y - grid.top) / rowHeight).toInt().coerceAtLeast(0)
        return Spot(inDock = false, gridOthers.getOrNull(row * HomeLayout.COLUMNS + column))
    }

    private fun reset() {
        app = null
        spot = null
    }
}

@Composable
fun rememberHomeDrag(): HomeDrag {
    val scope = rememberCoroutineScope()
    val iconMiddle = with(LocalDensity.current) { 36.dp.toPx() }
    return remember(scope, iconMiddle) { HomeDrag(scope, iconMiddle) }
}

@Composable
fun Modifier.dragsIcons(drag: HomeDrag, spotAt: (AppEntry, Offset) -> Spot, onDrop: (AppEntry, Spot) -> Unit): Modifier {
    val currentSpotAt by rememberUpdatedState(spotAt)
    val currentOnDrop by rememberUpdatedState(onDrop)
    return pointerInput(drag) { drag.follow(this, { app, at -> currentSpotAt(app, at) }, { app, spot -> currentOnDrop(app, spot) }) }
}

/** Slides to a new place instead of jumping there. */
fun Modifier.slidesToPlace(): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    var moving by remember { mutableStateOf<Animatable<IntOffset, *>?>(null) }
    onPlaced { target = it.positionInParent().round() }.offset {
        val animation = moving ?: Animatable(target, IntOffset.VectorConverter).also { moving = it }
        if (animation.targetValue != target) scope.launch { animation.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow)) }
        animation.value - target
    }
}
