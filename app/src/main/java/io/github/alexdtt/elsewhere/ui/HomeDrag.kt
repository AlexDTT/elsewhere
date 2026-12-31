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
import io.github.alexdtt.elsewhere.model.HomeWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Something on the home screen that can be moved. */
sealed interface HomeItem {
    val id: String

    data class App(val app: AppEntry) : HomeItem {
        override val id get() = app.id
    }

    data class Widget(val widget: HomeWidget) : HomeItem {
        override val id get() = widget.id
    }
}

/** Where something would land: right [before] another one, or last. */
data class Spot(val inDock: Boolean, val before: String?)

/**
 * An icon or widget on its way to another place. It is followed by the whole home screen, not by the icon itself, because
 * the icon leaves its old place as soon as the others make room for it.
 */
class HomeDrag(private val scope: CoroutineScope, private val iconMiddle: Float) {
    /** What is being moved. Null while nothing is. */
    var item by mutableStateOf<HomeItem?>(null)
        private set
    var spot by mutableStateOf<Spot?>(null)
        private set

    /** The middle of the floating icon or widget. */
    val position = Animatable(Offset.Zero, Offset.VectorConverter)

    /** Where things are on the home screen, without the movement they make to get there. */
    val places = HashMap<String, Rect>()
    var grid = Rect.Zero
    var dock = Rect.Zero
    var rowHeight = 0

    private var held: HomeItem? = null
    private var grip = Offset.Zero
    private var settling = false

    fun hold(item: HomeItem) {
        if (!settling) held = item
    }

    /** The middle of an icon without its name, or of a whole widget. */
    private fun HomeItem.middle() = places[id]?.let {
        if (this is HomeItem.Widget) it.center else Offset(it.center.x, it.top + minOf(it.height / 2, iconMiddle))
    }

    /** Follows one touch, which only becomes a move after an icon was held. */
    suspend fun follow(input: PointerInputScope, spotAt: (HomeItem, Offset) -> Spot, onDrop: (HomeItem, Spot) -> Unit) =
        input.awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (settling) return@awaitEachGesture
            held = null
            item = null
            var from: Offset? = null
            while (true) {
                // Before the icons get it, so nothing else reacts to the same movement.
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id }
                if (change == null || !change.pressed) break
                val holding = held ?: continue
                val start = from ?: change.position.also { from = it }
                if (item == null) {
                    if ((change.position - start).getDistance() < viewConfiguration.touchSlop) continue
                    grip = holding.middle()?.let { it - start } ?: Offset.Zero
                    item = holding
                }
                change.consume()
                val middle = change.position + grip
                scope.launch { position.snapTo(middle) }
                spot = spotAt(holding, middle)
            }
            held = null
            val moved = item
            val landing = spot
            if (moved == null || landing == null) return@awaitEachGesture reset()
            settling = true
            onDrop(moved, landing)
            scope.launch {
                try {
                    moved.middle()?.let { position.animateTo(it, spring(stiffness = Spring.StiffnessMediumLow)) }
                } finally {
                    settling = false
                    reset()
                }
            }
        }

    /** The others are shown in the grid and dock, without the one being moved. */
    fun spotAt(moving: HomeItem, point: Offset, gridOthers: List<String>, dockOthers: List<String>): Spot {
        if (moving is HomeItem.App && dock != Rect.Zero && point.y > dock.top - iconMiddle / 2) {
            val room = dockOthers.size + 1
            val index = ((point.x - dock.left) / (dock.width / room)).toInt().coerceIn(0, dockOthers.size)
            return Spot(inDock = true, dockOthers.getOrNull(index))
        }
        val columnWidth = grid.width / HomeLayout.COLUMNS
        val widget = (moving as? HomeItem.Widget)?.widget
        // A widget lands where its first corner is, which is the middle of the first cell it covers.
        val corner = if (widget == null) point else point - Offset((widget.columns - 1) * columnWidth / 2, (widget.rows - 1) * rowHeight / 2f)
        val column = ((corner.x - grid.left) / columnWidth).toInt().coerceIn(0, HomeLayout.COLUMNS - 1)
        val row = if (rowHeight == 0) 0 else ((corner.y - grid.top) / rowHeight).toInt().coerceAtLeast(0)
        return Spot(inDock = false, HomeLayout.at(gridOthers, row, column))
    }

    private fun reset() {
        item = null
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
fun Modifier.dragsItems(drag: HomeDrag, spotAt: (HomeItem, Offset) -> Spot, onDrop: (HomeItem, Spot) -> Unit): Modifier {
    val currentSpotAt by rememberUpdatedState(spotAt)
    val currentOnDrop by rememberUpdatedState(onDrop)
    return pointerInput(drag) { drag.follow(this, { item, at -> currentSpotAt(item, at) }, { item, spot -> currentOnDrop(item, spot) }) }
}

/** Slides to a new place instead of jumping there, unless something else moves it meanwhile. */
fun Modifier.slidesToPlace(isCarried: () -> Boolean = { false }): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    var moving by remember { mutableStateOf<Animatable<IntOffset, *>?>(null) }
    onPlaced { target = it.positionInParent().round() }.offset {
        val animation = moving ?: Animatable(target, IntOffset.VectorConverter).also { moving = it }
        if (isCarried()) {
            if (animation.value != target) scope.launch { animation.snapTo(target) }
            return@offset IntOffset.Zero
        }
        if (animation.targetValue != target) scope.launch { animation.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow)) }
        animation.value - target
    }
}
