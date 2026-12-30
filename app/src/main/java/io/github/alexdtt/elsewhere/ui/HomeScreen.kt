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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.HomeLayout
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
) {
    val byId = remember(apps) { apps.associateBy { it.id } }
    val drag = rememberHomeDrag()
    val moving = drag.app
    // While an icon is in hand, the others already show how it would look. Without room, nothing moves.
    val shown = moving?.let { app -> drag.spot?.let { layout.moved(app.id, it.inDock, it.before, byId.keys) } } ?: layout
    val grid = shown.grid.mapNotNull(byId::get)
    val dock = shown.dock.mapNotNull(byId::get)
    Box(
        Modifier.fillMaxSize().dragsIcons(
            drag,
            spotAt = { app, at -> drag.spotAt(at, layout.grid.filter { it != app.id && it in byId }, layout.dock.filter { it != app.id && it in byId }) },
            onDrop = { app, spot -> actions.move(app, spot.inDock, spot.before) },
        ),
    ) {
        Column(
            Modifier.fillMaxSize().swipeUpOrDown(onDrag, onSearch, onNotifications)
                .pointerInput(onSettings) { detectTapGestures(onLongPress = { onSettings() }) }.safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Clock(now, onClock, Modifier.padding(top = 16.dp, bottom = 20.dp))
            IconGrid(Modifier.padding(horizontal = 16.dp).onGloballyPositioned { drag.grid = it.boundsInRoot() }, { drag.rowHeight = it }) {
                grid.forEach { app ->
                    key(app.id) { LabelledApp(app, layout, actions, Modifier.inPlace(app, drag).fillMaxWidth(), drag) }
                }
            }
            Spacer(Modifier.weight(1f))
            SearchPill(background, onSearch)
            Dock(dock, layout, actions, background, drag)
            Spacer(Modifier.height(8.dp))
        }
        if (moving != null) Box(
            Modifier.offset { (drag.position.value - Offset(30.dp.toPx(), 30.dp.toPx())).round() }
                .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f },
        ) { AppIcon(moving, 60.dp) }
    }
}

/** Remembers where the icon belongs and slides there. Its place stays empty while it is in hand. */
private fun Modifier.inPlace(app: AppEntry, drag: HomeDrag) = this
    .onGloballyPositioned { drag.places[app.id] = it.boundsInRoot() }
    .slidesToPlace()
    .graphicsLayer { alpha = if (drag.app?.id == app.id) 0f else 1f }

/** Rows of icons. One layout for all of them, so an icon that changes rows can slide there. */
@Composable
private fun IconGrid(modifier: Modifier, onRowHeight: (Int) -> Unit, icons: @Composable () -> Unit) =
    Layout(icons, modifier.fillMaxWidth()) { measurables, limits ->
        val width = limits.maxWidth / HomeLayout.COLUMNS
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        val rowHeight = if (placeables.isEmpty()) 0 else placeables.maxOf { it.height } + 4.dp.roundToPx()
        onRowHeight(rowHeight)
        val rows = (placeables.size + HomeLayout.COLUMNS - 1) / HomeLayout.COLUMNS
        layout(limits.maxWidth, rows * rowHeight) {
            placeables.forEachIndexed { index, icon ->
                icon.placeRelative(index % HomeLayout.COLUMNS * width, index / HomeLayout.COLUMNS * rowHeight)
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
    if (apps.isEmpty() && drag.app == null) return SideEffect { drag.dock = Rect.Zero }
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().onGloballyPositioned { drag.dock = it.boundsInRoot() }
            .frosted(background, RoundedCornerShape(34.dp)).padding(vertical = 16.dp, horizontal = 4.dp).heightIn(min = 60.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { app ->
            key(app.id) {
                AppItem(app, layout, actions, Modifier.inPlace(app, drag).clip(RoundedCornerShape(percent = 20)), drag) {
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
