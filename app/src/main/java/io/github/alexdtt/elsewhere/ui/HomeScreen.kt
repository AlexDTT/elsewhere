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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.HomeLayout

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
    Column(
        Modifier.fillMaxSize().swipeUpOrDown(onDrag, onSearch, onNotifications)
            .pointerInput(onSettings) { detectTapGestures(onLongPress = { onSettings() }) }.safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Clock(now, onClock, Modifier.padding(top = 16.dp, bottom = 20.dp))
        layout.grid.mapNotNull(byId::get).chunked(HomeLayout.COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp)) {
                row.forEach { app ->
                    LabelledApp(app, layout, actions, Modifier.weight(1f))
                }
                repeat(HomeLayout.COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.weight(1f))
        SearchPill(background, onSearch)
        Dock(layout.dock.mapNotNull(byId::get), layout, actions, background)
        Spacer(Modifier.height(8.dp))
    }
}

/** Looks small, but the area that reacts to touch is a comfortable 48 dp high. */
@Composable
private fun SearchPill(background: Background?, onSearch: () -> Unit) {
    Box(
        Modifier.height(48.dp).clickable(interactionSource = null, indication = null, onClick = onSearch)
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

@Composable
private fun Dock(apps: List<AppEntry>, layout: HomeLayout, actions: AppActions, background: Background?) {
    if (apps.isEmpty()) return
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().frosted(background, RoundedCornerShape(34.dp))
            .padding(vertical = 16.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { app ->
            AppItem(app, layout, actions, Modifier.clip(RoundedCornerShape(percent = 20))) {
                AppIcon(app, 60.dp, description = app.label)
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
        modifier.clickable(interactionSource = null, indication = null, onClick = onClick),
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
