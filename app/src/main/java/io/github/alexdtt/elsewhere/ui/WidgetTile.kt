package io.github.alexdtt.elsewhere.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.TileSize

/** The widgets on the home screen or in search and what can be done with them. */
data class HomeWidgets(
    /** The ones to show, by their ID, with their names. */
    val shown: Map<String, String> = emptyMap(),
    /** The numbers of the ones that Android fills. */
    val ready: Set<Int> = emptySet(),
    val view: (Context, Int) -> View = { context, _ -> View(context) },
    val add: () -> Unit = {},
    val addAgain: (HomeWidget) -> Unit = {},
    val resize: (HomeWidget, TileSize) -> Unit = { _, _ -> },
    val remove: (HomeWidget) -> Unit = {},
    /** Puts it right before what has the last value as its ID, or at the end. */
    val move: (HomeWidget, String?) -> Unit = { _, _ -> },
)

private val shape = RoundedCornerShape(22.dp)

/**
 * Its app draws it and answers taps. Press and hold belongs to the launcher, for the menu and for moving it.
 * Without [drag], the menu moves it.
 */
@Composable
fun WidgetTile(widget: HomeWidget, moves: Moves, widgets: HomeWidgets, modifier: Modifier, empty: Modifier, drag: HomeDrag? = null) {
    var menuOpen by remember { mutableStateOf(false) }
    var choosesSize by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val name = widgets.shown[widget.id].orEmpty()
    val options = stringResource(R.string.options)
    val actions = moves.asActions()
    val focus = LocalFocusManager.current
    fun openMenu() {
        focus.clearFocus()
        choosesSize = false
        menuOpen = true
    }
    if (drag?.item != null) menuOpen = false
    Box(
        modifier
            .semantics {
                contentDescription = name
                customActions = actions
                onLongClick(options) { openMenu(); true }
            }
            .held {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                drag?.hold(HomeItem.Widget(widget))
                openMenu()
            },
    ) {
        if (widget.number in widgets.ready) AndroidView({ widgets.view(it, widget.number) }, Modifier.fillMaxSize().clip(shape))
        else Column(
            Modifier.fillMaxSize().clip(shape).then(empty).clickable(role = Role.Button) { widgets.addAgain(widget) }.padding(12.dp),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Text(name, fontSize = 15.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.widget_again), color = QuietInk, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        }
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = DpOffset(16.dp, 0.dp)) {
            if (choosesSize) HomeWidget.SIZES.forEach { size ->
                MenuChoice(stringResource(size.title), isCurrent = size == widget.size) { menuOpen = false; widgets.resize(widget, size) }
            } else {
                DropdownMenuItem(text = { Text(stringResource(R.string.size)) }, onClick = { choosesSize = true })
                if (drag == null) MoveChoices(moves) { menuOpen = false }
                DropdownMenuItem(
                    text = { Text(stringResource(if (drag == null) R.string.remove_widget else R.string.remove)) },
                    onClick = { menuOpen = false; widgets.remove(widget) },
                )
            }
        }
    }
}

/** For places where nothing can be dragged. */
@Composable
fun MoveChoices(moves: Moves, onClose: () -> Unit) {
    moves.earlier?.let { DropdownMenuItem(text = { Text(stringResource(R.string.move_earlier)) }, onClick = { onClose(); it() }) }
    moves.later?.let { DropdownMenuItem(text = { Text(stringResource(R.string.move_later)) }, onClick = { onClose(); it() }) }
}

/** Notices a long press before the widget does. From then on the widget gets nothing more of that touch. */
@Composable
private fun Modifier.held(onHold: () -> Unit): Modifier {
    val currentOnHold by rememberUpdatedState(onHold)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id } ?: break
                    if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                }
                true
            }
            if (ended != null) return@awaitEachGesture
            currentOnHold()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}
