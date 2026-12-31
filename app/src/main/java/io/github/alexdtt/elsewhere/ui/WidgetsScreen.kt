package io.github.alexdtt.elsewhere.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.WidgetKind

/** Every widget that may go on the home screen, by app. */
@Composable
fun WidgetsScreen(
    apps: List<AppEntry>,
    kinds: List<WidgetKind>,
    preview: suspend (WidgetKind) -> ImageBitmap?,
    onAdd: (WidgetKind, TileSize) -> Unit,
) {
    val byApp = remember(apps, kinds) {
        val offered = kinds.groupBy { it.packageName }
        apps.filter { it.profile == null && it.packageName in offered }.distinctBy { it.packageName }.map { it to offered.getValue(it.packageName) }
    }
    LazyColumn(Modifier.fillMaxSize().announced(R.string.add_widget).safeDrawingPadding()) {
        item {
            Text(
                stringResource(R.string.add_widget), Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
                fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(if (byApp.isEmpty()) R.string.no_widgets else R.string.widgets_summary),
                Modifier.padding(horizontal = 20.dp), color = QuietInk, fontSize = 14.sp, lineHeight = 20.sp,
            )
        }
        items(byApp, key = { (app) -> app.id }) { (app, offered) ->
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, 28.dp)
                Text(app.label, Modifier.padding(start = 10.dp).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Section {
                offered.forEachIndexed { index, kind ->
                    if (index > 0) Separator()
                    KindRow(app, kind, preview) { onAdd(kind, it) }
                }
            }
        }
        item { Box(Modifier.padding(bottom = 28.dp)) }
    }
}

@Composable
private fun KindRow(app: AppEntry, kind: WidgetKind, preview: suspend (WidgetKind) -> ImageBitmap?, onAdd: (TileSize) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val picture by produceState<ImageBitmap?>(null, kind) { value = preview(kind) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { menuOpen = true }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(96.dp, 72.dp), contentAlignment = Alignment.Center) {
                picture?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) } ?: AppIcon(app, 40.dp)
            }
            Text(kind.label, Modifier.padding(start = 16.dp), fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = DpOffset(16.dp, 0.dp)) {
            HomeWidget.SIZES.forEach { size ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(size.title), fontSize = 16.sp)
                            if (size == kind.suggested) Text(stringResource(R.string.setup_suggested), color = QuietInk, fontSize = 13.sp)
                        }
                    },
                    onClick = { menuOpen = false; onAdd(size) },
                )
            }
        }
    }
}
