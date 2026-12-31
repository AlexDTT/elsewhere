package io.github.alexdtt.elsewhere.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.ClockSide
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget

@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    layout: HomeLayout,
    actions: AppActions,
    now: Long,
    background: Background?,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onClock: () -> Unit,
    onNotifications: () -> Unit = {},
    onDrag: Drag = {},
    widgets: HomeWidgets = HomeWidgets(),
    onCustomiseClock: () -> Unit = {},
    onPlaceClock: (ClockHeight, ClockSide) -> Unit = { _, _ -> },
) {
    val byId = remember(apps) { apps.associateBy { it.id } }
    val drag = rememberHomeDrag()
    val moving = drag.item
    val present = byId.keys + widgets.shown.keys
    // While something is in hand, the others already show how it would look. Without room, nothing moves.
    val shown = moving?.let { item ->
        when (val spot = drag.spot) {
            is Spot.Among -> layout.moved(item.id, spot.inDock, spot.before, present)
            is Spot.ForClock -> layout.withLook(layout.look.copy(height = spot.height, side = spot.side), present)
            null -> null
        }
    } ?: layout
    val look = shown.look
    val grid = HomeLayout.fitting(shown.grid.filter { it in present }, look.splitsGrid)
    val starts = HomeLayout.arrange(grid, look.splitsGrid).orEmpty()
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    val dock = shown.dock.mapNotNull(byId::get)
    Box(
        Modifier.fillMaxSize().dragsItems(
            drag,
            spotAt = { item, at ->
                val others = layout.grid.filter { it != item.id && it in present }
                drag.spotAt(item, at, others, layout.dock.filter { it != item.id && it in byId }, layout.look.splitsGrid)
            },
            onDrop = { item, spot ->
                when (spot) {
                    is Spot.ForClock -> onPlaceClock(spot.height, spot.side)
                    is Spot.Among -> when (item) {
                        is HomeItem.App -> actions.move(item.app, spot.inDock, spot.before)
                        is HomeItem.Widget -> widgets.move(item.widget, spot.before)
                        HomeItem.Clock -> Unit
                    }
                }
            },
        ),
    ) {
        Column(
            Modifier.fillMaxSize().swipeUpOrDown(onDrag, onSearch, onNotifications)
                .pointerInput(Unit) { detectTapGestures(onLongPress = { menuAt = it }) }.safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HomeGrid(
                grid, starts, look,
                // A widget or the clock in hand can pass over the dock.
                Modifier.weight(1f).zIndex(if (moving == null || moving is HomeItem.App) 0f else 1f).padding(horizontal = 16.dp)
                    .onGloballyPositioned { drag.grid = it.boundsInRoot() },
                onRows = { drag.rows = it },
                clock = {
                    HomeClock(
                        now, look, drag, onClock, onCustomiseClock, onPlaceClock,
                        // At the sides it lines up with the icons.
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp).inPlaceOrHand(HomeItem.Clock.id, drag, (-10).dp),
                    )
                },
            ) {
                grid.forEach { id ->
                    val widget = HomeWidget.parse(id)
                    // A widget keeps its number when its size changes, so it doesn't have to be drawn again.
                    if (widget != null) key(widget.number) { WidgetTile(widget, moves(widget.id, layout.grid) { widgets.move(widget, it) }, widgets, Modifier.inPlaceOrHand(id, drag, 6.dp).padding(6.dp), Modifier.frosted(background, RectangleShape), drag) }
                    else byId[id]?.let { key(id) { LabelledApp(it, layout, actions, Modifier.inPlace(id, drag).fillMaxWidth(), drag, look.showsAppNames) } }
                }
            }
            SearchPill(background, onSearch)
            Dock(dock, layout, actions, background, drag)
            Spacer(Modifier.height(8.dp))
        }
        if (moving is HomeItem.App) Box(
            Modifier.offset { (drag.position.value - Offset(30.dp.toPx(), 30.dp.toPx())).round() }
                .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f },
        ) { AppIcon(moving.app, 60.dp) }
        menuAt?.let { at ->
            Box(Modifier.offset { at.round() }) {
                DropdownMenu(true, onDismissRequest = { menuAt = null }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_widget)) }, onClick = { menuAt = null; widgets.add() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.launcher_settings)) }, onClick = { menuAt = null; onSettings() })
                }
            }
        }
    }
}

/** Remembers where an icon belongs and slides there. While it is in hand, only its shadow is there. */
private fun Modifier.inPlace(id: String, drag: HomeDrag) = this
    .onGloballyPositioned { drag.places[id] = it.boundsInRoot() }
    .slidesToPlace()
    .drawBehind {
        if (drag.item?.id != id) return@drawBehind
        val side = 60.dp.toPx()
        // In the grid the icon has its name below. In the dock it is alone.
        val top = if (size.height > side + 1) 6.dp.toPx() else 0f
        landing(Offset((size.width - side) / 2, top), Size(side, side), side * 0.2f)
    }
    .graphicsLayer { alpha = if (drag.item?.id == id) 0f else 1f }

/** The same for a widget or the clock, but they follow the finger themselves and leave their shadow where they land. */
private fun Modifier.inPlaceOrHand(id: String, drag: HomeDrag, inset: Dp) = this
    .zIndex(if (drag.item?.id == id) 1f else 0f)
    .onGloballyPositioned { drag.places[id] = it.boundsInRoot() }
    .slidesToPlace(isCarried = { drag.item?.id == id })
    .drawBehind {
        if (drag.item?.id != id) return@drawBehind
        val gap = inset.toPx()
        landing(Offset(gap, gap), Size(size.width - 2 * gap, size.height - 2 * gap), 22.dp.toPx())
    }
    .graphicsLayer {
        val place = drag.places[id]
        if (drag.item?.id != id || place == null) return@graphicsLayer
        val way = drag.position.value - place.center
        translationX = way.x
        translationY = way.y
        scaleX = 1.04f
        scaleY = 1.04f
    }

/** Shows where something in hand will land. The light edge keeps it visible on a dark photo. */
private fun DrawScope.landing(at: Offset, size: Size, corner: Float) {
    drawRoundRect(Color.Black.copy(alpha = 0.32f), at, size, CornerRadius(corner))
    drawRoundRect(Ink.copy(alpha = 0.55f), at, size, CornerRadius(corner), style = Stroke(1.5.dp.toPx()))
}

/**
 * Rows of icons with widgets among them, and the [clock] above, between or below them. One layout for everything, so
 * whatever changes rows can slide there.
 */
@Composable
private fun HomeGrid(
    ids: List<String>,
    starts: List<Int>,
    look: HomeLook,
    modifier: Modifier,
    onRows: (Rows) -> Unit,
    clock: @Composable () -> Unit,
    items: @Composable () -> Unit,
) {
    val sizes = remember(ids) { ids.map { id -> HomeWidget.parse(id)?.let { it.columns to it.rows } } }
    Layout({ clock(); items() }, modifier.fillMaxWidth()) { measurables, limits ->
        val time = measurables.first().measure(Constraints(maxWidth = limits.maxWidth))
        val others = measurables.drop(1)
        val width = limits.maxWidth / HomeLayout.COLUMNS
        val icons = others.mapIndexed { index, item -> if (sizes[index] == null) item.measure(Constraints.fixedWidth(width)) else null }
        // An icon with its name below, also when there is none to measure.
        val iconHeight = icons.maxOfOrNull { it?.height ?: 0 }?.takeIf { it > 0 } ?: (77.dp.roundToPx() + 16.sp.roundToPx())
        val rowHeight = iconHeight + 4.dp.roundToPx()
        val lines = Rows(
            rowHeight,
            top = if (look.height == ClockHeight.TOP) time.height else 8.dp.roundToPx(),
            gap = if (look.height == ClockHeight.MIDDLE) time.height else 0,
        )
        onRows(lines)
        val placeables = others.mapIndexed { index, item ->
            icons[index] ?: sizes[index]!!.let { (columns, rows) -> item.measure(Constraints.fixed(columns * width, rows * rowHeight)) }
        }
        val used = (sizes.indices.maxOfOrNull { starts[it] / HomeLayout.COLUMNS + (sizes[it]?.second ?: 1) } ?: 0) * rowHeight
        val height = limits.maxHeight
        layout(limits.maxWidth, height) {
            time.place(
                when (look.side) {
                    ClockSide.LEFT -> 0
                    ClockSide.CENTER -> (limits.maxWidth - time.width) / 2
                    ClockSide.RIGHT -> limits.maxWidth - time.width
                },
                when (look.height) {
                    ClockHeight.TOP -> 0
                    ClockHeight.MIDDLE -> lines.top + HomeLayout.HALF * rowHeight
                    ClockHeight.BOTTOM -> maxOf(lines.top + used, height - time.height)
                },
            )
            placeables.forEachIndexed { index, item ->
                val row = starts[index] / HomeLayout.COLUMNS
                val y = lines.top + row * rowHeight + if (row >= HomeLayout.HALF) lines.gap else 0
                item.placeRelative(starts[index] % HomeLayout.COLUMNS * width, y)
            }
        }
    }
}

/** Looks small, but the area that reacts to touch is a comfortable 48 dp high. */
@Composable
private fun SearchPill(background: Background?, onSearch: () -> Unit) {
    Box(
        Modifier.height(48.dp).clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onSearch)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.frosted(background, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_search), contentDescription = null, Modifier.size(13.dp))
            Text(stringResource(R.string.search), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Without apps it only shows while an icon is in hand, as a place to drop it. */
@Composable
private fun Dock(apps: List<AppEntry>, layout: HomeLayout, actions: AppActions, background: Background?, drag: HomeDrag) {
    if (apps.isEmpty() && drag.item !is HomeItem.App) return SideEffect { drag.dock = Rect.Zero }
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().onGloballyPositioned { drag.dock = it.boundsInRoot() }
            .frosted(background, RoundedCornerShape(34.dp)).padding(vertical = 16.dp, horizontal = 4.dp).heightIn(min = 60.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { app ->
            key(app.id) {
                AppItem(app, layout, actions, Modifier.inPlace(app.id, drag).clip(RoundedCornerShape(percent = 20)), drag) {
                    AppIcon(app, 60.dp, description = app.spoken)
                }
            }
        }
    }
}
