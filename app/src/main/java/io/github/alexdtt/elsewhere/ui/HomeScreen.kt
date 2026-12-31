package io.github.alexdtt.elsewhere.ui

import android.text.format.DateFormat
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeWidget
import java.util.Date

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
) {
    val byId = remember(apps) { apps.associateBy { it.id } }
    val drag = rememberHomeDrag()
    val moving = drag.item
    val present = byId.keys + widgets.shown.keys
    // While something is in hand, the others already show how it would look. Without room, nothing moves.
    val shown = moving?.let { item -> drag.spot?.let { layout.moved(item.id, it.inDock, it.before, present) } } ?: layout
    val grid = HomeLayout.fitting(shown.grid.filter { it in present })
    val starts = HomeLayout.arrange(grid).orEmpty()
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    val dock = shown.dock.mapNotNull(byId::get)
    Box(
        Modifier.fillMaxSize().dragsItems(
            drag,
            spotAt = { item, at -> drag.spotAt(item, at, layout.grid.filter { it != item.id && it in present }, layout.dock.filter { it != item.id && it in byId }) },
            onDrop = { item, spot ->
                when (item) {
                    is HomeItem.App -> actions.move(item.app, spot.inDock, spot.before)
                    is HomeItem.Widget -> widgets.move(item.widget, spot.before)
                }
            },
        ),
    ) {
        Column(
            Modifier.fillMaxSize().swipeUpOrDown(onDrag, onSearch, onNotifications)
                .pointerInput(Unit) { detectTapGestures(onLongPress = { menuAt = it }) }.safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Clock(now, onClock, Modifier.padding(top = 16.dp, bottom = 20.dp))
            HomeGrid(grid, starts, Modifier.zIndex(if (moving is HomeItem.Widget) 1f else 0f).padding(horizontal = 16.dp).onGloballyPositioned { drag.grid = it.boundsInRoot() }, { drag.rowHeight = it }) {
                grid.forEach { id ->
                    val widget = HomeWidget.parse(id)
                    // A widget keeps its number when its size changes, so it doesn't have to be drawn again.
                    if (widget != null) key(widget.number) { WidgetTile(widget, moves(widget.id, layout.grid) { widgets.move(widget, it) }, widgets, Modifier.inPlaceOrHand(id, drag).padding(6.dp), Modifier.frosted(background, RectangleShape), drag) }
                    else byId[id]?.let { key(id) { LabelledApp(it, layout, actions, Modifier.inPlace(id, drag).fillMaxWidth(), drag) } }
                }
            }
            Spacer(Modifier.weight(1f))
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

/** Remembers where an icon belongs and slides there. Its place stays empty while it is in hand. */
private fun Modifier.inPlace(id: String, drag: HomeDrag) = this
    .onGloballyPositioned { drag.places[id] = it.boundsInRoot() }
    .slidesToPlace()
    .graphicsLayer { alpha = if (drag.item?.id == id) 0f else 1f }

/** The same for a widget, but it follows the finger itself, because only its app can draw it. */
private fun Modifier.inPlaceOrHand(id: String, drag: HomeDrag) = this
    .zIndex(if (drag.item?.id == id) 1f else 0f)
    .onGloballyPositioned { drag.places[id] = it.boundsInRoot() }
    .slidesToPlace(isCarried = { drag.item?.id == id })
    .graphicsLayer {
        val place = drag.places[id]
        if (drag.item?.id != id || place == null) return@graphicsLayer
        val way = drag.position.value - place.center
        translationX = way.x
        translationY = way.y
        scaleX = 1.04f
        scaleY = 1.04f
    }

/** Rows of icons with widgets among them. One layout for everything, so whatever changes rows can slide there. */
@Composable
private fun HomeGrid(ids: List<String>, starts: List<Int>, modifier: Modifier, onRowHeight: (Int) -> Unit, items: @Composable () -> Unit) {
    val sizes = remember(ids) { ids.map { id -> HomeWidget.parse(id)?.let { it.columns to it.rows } } }
    Layout(items, modifier.fillMaxWidth()) { measurables, limits ->
        val width = limits.maxWidth / HomeLayout.COLUMNS
        val icons = measurables.mapIndexed { index, item -> if (sizes[index] == null) item.measure(Constraints.fixedWidth(width)) else null }
        // An icon with its name below, also when there is none to measure.
        val iconHeight = icons.maxOfOrNull { it?.height ?: 0 }?.takeIf { it > 0 } ?: (77.dp.roundToPx() + 16.sp.roundToPx())
        val rowHeight = iconHeight + 4.dp.roundToPx()
        onRowHeight(rowHeight)
        val placeables = measurables.mapIndexed { index, item ->
            icons[index] ?: sizes[index]!!.let { (columns, rows) -> item.measure(Constraints.fixed(columns * width, rows * rowHeight)) }
        }
        val rows = sizes.indices.maxOfOrNull { starts[it] / HomeLayout.COLUMNS + (sizes[it]?.second ?: 1) } ?: 0
        layout(limits.maxWidth, rows * rowHeight) {
            placeables.forEachIndexed { index, item ->
                item.placeRelative(starts[index] % HomeLayout.COLUMNS * width, starts[index] / HomeLayout.COLUMNS * rowHeight)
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

/** Tapping it opens the clock app, for alarms and timers. */
@Composable
private fun Clock(now: Long, onClick: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = Date(now)
    val time = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    Column(
        modifier.clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.show_alarms), onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), date).toString(),
            style = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, shadow = TextShadow),
        )
        Text(
            DateFormat.format(time, date).toString(),
            style = TextStyle(fontSize = 80.sp, lineHeight = 88.sp, fontWeight = FontWeight.Medium, shadow = TextShadow),
        )
    }
}
