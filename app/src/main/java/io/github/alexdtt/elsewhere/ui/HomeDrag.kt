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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.ClockSide
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeWidget
import kotlin.math.abs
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

    data object Clock : HomeItem {
        override val id = "clock"
    }
}

/** Where something would land. */
sealed interface Spot {
    /** Right [before] another one, or last. */
    data class Among(val inDock: Boolean, val before: String?) : Spot

    data class ForClock(val height: ClockHeight, val side: ClockSide) : Spot
}

/** Where the rows of the grid are: how high each is, where the first starts and how much room the clock takes after the second. */
data class Rows(val height: Int = 0, val top: Int = 0, val gap: Int = 0)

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

    /** The middle of what floats. */
    val position = Animatable(Offset.Zero, Offset.VectorConverter)

    /** Where things are on the home screen, without the movement they make to get there. */
    val places = mutableStateMapOf<String, Rect>()
    var grid = Rect.Zero
    var dock = Rect.Zero
    var rows = Rows()

    private var held: HomeItem? = null
    private var grip = Offset.Zero
    private var settling = false

    fun hold(item: HomeItem) {
        if (!settling) held = item
    }

    /** The middle of an icon without its name, or of a whole widget or clock. */
    private fun HomeItem.middle() = places[id]?.let {
        if (this !is HomeItem.App) it.center else Offset(it.center.x, it.top + minOf(it.height / 2, iconMiddle))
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
    fun spotAt(moving: HomeItem, point: Offset, gridOthers: List<String>, dockOthers: List<String>, split: Boolean): Spot {
        if (moving == HomeItem.Clock) return clockSpot(point)
        if (moving is HomeItem.App && dock != Rect.Zero && point.y > dock.top - iconMiddle / 2) {
            val room = dockOthers.size + 1
            val index = ((point.x - dock.left) / (dock.width / room)).toInt().coerceIn(0, dockOthers.size)
            return Spot.Among(inDock = true, dockOthers.getOrNull(index))
        }
        val columnWidth = grid.width / HomeLayout.COLUMNS
        val widget = (moving as? HomeItem.Widget)?.widget
        // A widget lands where its first corner is, which is the middle of the first cell it covers.
        val corner = if (widget == null) point else point - Offset((widget.columns - 1) * columnWidth / 2, (widget.rows - 1) * rows.height / 2f)
        val column = ((corner.x - grid.left) / columnWidth).toInt().coerceIn(0, HomeLayout.COLUMNS - 1)
        val half = HomeLayout.HALF * rows.height
        val y = (corner.y - grid.top - rows.top).let { if (it > half) maxOf(half.toFloat(), it - rows.gap) else it }
        val row = if (rows.height == 0) 0 else (y / rows.height).toInt().coerceAtLeast(0)
        return Spot.Among(inDock = false, HomeLayout.at(gridOthers, row, column, split))
    }

    /** The place whose middle is nearest. */
    private fun clockSpot(point: Offset): Spot {
        val size = places[HomeItem.Clock.id]?.size ?: Size.Zero
        val heights = mapOf(
            ClockHeight.TOP to grid.top + size.height / 2,
            ClockHeight.MIDDLE to grid.top + HomeLayout.HALF * rows.height + size.height / 2,
            ClockHeight.BOTTOM to grid.bottom - size.height / 2,
        )
        val sides = mapOf(
            ClockSide.LEFT to grid.left + size.width / 2,
            ClockSide.CENTER to grid.center.x,
            ClockSide.RIGHT to grid.right - size.width / 2,
        )
        return Spot.ForClock(heights.minBy { abs(it.value - point.y) }.key, sides.minBy { abs(it.value - point.x) }.key)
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
