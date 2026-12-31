package io.github.alexdtt.elsewhere.ui

import android.graphics.Rect
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.TileSize
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class AppActions(
    /** The second value is where the icon is on screen. */
    val open: (AppEntry, Rect?) -> Unit,
    val addToGrid: (AppEntry) -> Unit,
    val addToDock: (AppEntry) -> Unit,
    val remove: (AppEntry) -> Unit,
    /** Browsers stay off the home screen. */
    val canPlace: (AppEntry) -> Boolean,
    val shortcuts: suspend (AppEntry) -> List<Shortcut>,
    val openShortcut: (AppEntry, Shortcut, Rect?) -> Unit,
    val info: (AppEntry) -> Unit,
    val uninstall: (AppEntry) -> Unit,
    /** Puts an app in the dock or grid, right before the app with the last value as its ID, or at the end. */
    val move: (AppEntry, Boolean, String?) -> Unit,
    /** Only on the search screen. */
    val groups: GroupChoice? = null,
)

/** The search groups an app can be moved to. */
class GroupChoice(val of: (AppEntry) -> Category, val name: @Composable (Category) -> String, val move: (AppEntry, Category) -> Unit)

val Ink = Color(0xFFF2F2F4)
val QuietInk = Color(0xFFC9CCD2)
val Panel = Color(0xFF26282D)

/** Keeps white text readable on a bright photo. */
val TextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), blurRadius = 6f)

val TileSize.title
    @StringRes get() = when (this) {
        TileSize.SMALL -> R.string.size_small
        TileSize.WIDE -> R.string.size_wide
        TileSize.TALL -> R.string.size_tall
        TileSize.LARGE -> R.string.size_large
    }

@Composable
fun CalmTheme(content: @Composable () -> Unit) {
    val background = colorResource(R.color.background)
    val colors = darkColorScheme(
        primary = Ink, background = background, surface = background, surfaceContainer = Panel,
        onBackground = Ink, onSurface = Ink, onSurfaceVariant = QuietInk,
    )
    MaterialTheme(colorScheme = colors, shapes = Shapes(extraSmall = RoundedCornerShape(14.dp))) {
        Surface(Modifier.fillMaxSize(), color = background, contentColor = Ink) {
            // Material spaces letters widely by default.
            ProvideTextStyle(TextStyle(letterSpacing = (-0.01).em), content)
        }
    }
}

/**
 * The photo behind the home screen. With [blur] going from 0 to 1 it turns into the blurred and darker version
 * behind the other screens. Only drawing reads [blur], so nothing else is redone while it changes.
 */
@Composable
fun Backdrop(background: Background?, blur: () -> Float, content: @Composable () -> Unit) = Box(
    Modifier.fillMaxSize().drawBehind {
        if (background == null) return@drawBehind
        val amount = blur()
        val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
        if (amount < 1f) drawImage(background.photo, dstSize = whole, filterQuality = FilterQuality.Low)
        if (amount > 0f) drawImage(background.blurred, dstSize = whole, alpha = amount, filterQuality = FilterQuality.High)
        drawRect(Color.Black, alpha = 0.15f + 0.5f * amount)
    },
) { content() }

/** A see-through panel that blurs the photo behind it. Plain grey without a photo. */
fun Modifier.frosted(background: Background?, shape: Shape) = window(background, shape, Color.White.copy(alpha = 0.18f)) { it.blurred }

/** Shows the photo as it is on the home screen, also where the rest of the screen is blurred. */
fun Modifier.clearView(background: Background?, shape: Shape) = window(background, shape, Color.Black.copy(alpha = 0.15f)) { it.photo }

private fun Modifier.window(background: Background?, shape: Shape, tint: Color, picture: (Background) -> ImageBitmap): Modifier = composed {
    if (background == null) return@composed clip(shape).background(Panel)
    var position by remember { mutableStateOf(Offset.Zero) }
    val root = LocalView.current
    onGloballyPositioned { position = it.positionInRoot() }.clip(shape).drawBehind {
        drawImage(
            picture(background),
            dstOffset = IntOffset(-position.x.roundToInt(), -position.y.roundToInt()),
            dstSize = IntSize(root.width, root.height),
            filterQuality = FilterQuality.High,
        )
        drawRect(tint)
    }
}

@Composable
fun AppIcon(app: AppEntry, size: Dp, description: String? = null) {
    Image(
        app.icon,
        contentDescription = description,
        modifier = Modifier.size(size),
    )
}

/** A screen reader says [title] when this comes on screen. */
@Composable
fun Modifier.announced(@StringRes title: Int) = announced(stringResource(title))

/** Names a text field, also once something is typed in it. */
fun Modifier.labelled(name: String) = semantics { contentDescription = name }

fun Modifier.announced(title: String) = semantics { paneTitle = title }

/** Its mark on the icon can't be heard, so a work app is read out with the name Android gives it. */
fun Modifier.spokenAs(app: AppEntry) = if (app.profile == null) this else semantics { contentDescription = app.spoken }

/** An app as it looks on the home screen: its icon with the name below. A hidden name keeps its room and is still read out. */
@Composable
fun LabelledApp(
    app: AppEntry,
    layout: HomeLayout,
    actions: AppActions,
    modifier: Modifier = Modifier,
    drag: HomeDrag? = null,
    showsName: Boolean = true,
) =
    AppItem(app, layout, actions, modifier.clip(RoundedCornerShape(16.dp)), drag) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(app, 60.dp, description = app.spoken.takeIf { !showsName })
            if (showsName) Text(
                app.label,
                Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp).spokenAs(app),
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, shadow = TextShadow),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            ) else Spacer(Modifier.height(5.dp + with(LocalDensity.current) { 16.sp.toDp() }))
        }
    }

/** Tap opens the app. Press and hold shows what else it can do. With [drag], moving on from there picks it up. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppItem(
    app: AppEntry,
    layout: HomeLayout,
    actions: AppActions,
    modifier: Modifier = Modifier,
    drag: HomeDrag? = null,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var shortcuts by remember { mutableStateOf(emptyList<Shortcut>()) }
    if (drag?.item != null) menuOpen = false
    var choosesGroup by remember { mutableStateOf(false) }
    val options = stringResource(R.string.options)
    val inDock = app.id in layout.dock
    val moves = if (drag == null) emptyList() else moves(app.id, if (inDock) layout.dock else layout.grid) { actions.move(app, inDock, it) }.asActions()
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInWindow().toAndroidRectF().run { Rect().also(::roundOut) } }
            .graphicsLayer { alpha = if (pressed) 0.55f else 1f }
            .semantics { if (moves.isNotEmpty()) customActions = moves }
            .combinedClickable(
                interactionSource = touches,
                indication = null,
                role = Role.Button,
                onLongClickLabel = options,
                onClick = { actions.open(app, bounds) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    drag?.hold(HomeItem.App(app))
                    focus.clearFocus() // Or the keyboard would come back with the home screen.
                    choosesGroup = false
                    scope.launch {
                        shortcuts = actions.shortcuts(app) // Before the menu opens, so nothing moves under the finger.
                        if (drag?.item == null) menuOpen = true
                    }
                },
            ),
    ) {
        content()
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = DpOffset(16.dp, 0.dp)) {
            @Composable
            fun Choice(text: Int, action: (AppEntry) -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(text)) },
                onClick = { menuOpen = false; action(app) },
            )
            val groups = actions.groups
            if (choosesGroup && groups != null) {
                Category.entries.forEach { category ->
                    val isCurrent = category == groups.of(app)
                    MenuChoice(groups.name(category), isCurrent) { menuOpen = false; groups.move(app, category) }
                }
                return@DropdownMenu
            }
            shortcuts.forEach { shortcut ->
                DropdownMenuItem(
                    text = { Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { shortcut.icon?.let { Image(it, contentDescription = null, Modifier.size(28.dp)) } },
                    onClick = { menuOpen = false; actions.openShortcut(app, shortcut, bounds) },
                )
            }
            if (shortcuts.isNotEmpty()) MenuLine()
            if (actions.canPlace(app)) {
                if (app.id !in layout.grid) Choice(R.string.add_to_home, actions.addToGrid)
                if (app.id !in layout.dock) Choice(R.string.add_to_dock, actions.addToDock)
                if (app.id in layout) Choice(R.string.remove, actions.remove)
                MenuLine()
            }
            if (groups != null) DropdownMenuItem(text = { Text(stringResource(R.string.move_to_group)) }, onClick = { choosesGroup = true })
            Choice(R.string.app_info, actions.info)
            if (app.canUninstall) Choice(R.string.uninstall, actions.uninstall)
        }
    }
}

/** One of several choices in a menu, with a tick on the one in use. */
@Composable
fun MenuChoice(text: String, isCurrent: Boolean, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    trailingIcon = { if (isCurrent) Text("✓", Modifier.clearAndSetSemantics {}, fontSize = 16.sp) },
    onClick = onClick,
    modifier = Modifier.semantics { selected = isCurrent },
)

/** Moving something one place along. Null where there is nowhere to go. */
class Moves(val earlier: (() -> Unit)?, val later: (() -> Unit)?)

fun moves(id: String, items: List<String>, move: (before: String?) -> Unit): Moves {
    val place = items.indexOf(id)
    return Moves(
        earlier = { move(items[place - 1]) }.takeIf { place > 0 },
        later = { move(items.getOrNull(place + 2)) }.takeIf { place in 0 until items.lastIndex },
    )
}

/** For screen readers, which can't drag. */
@Composable
fun Moves.asActions(): List<CustomAccessibilityAction> = listOfNotNull(
    earlier?.let { CustomAccessibilityAction(stringResource(R.string.move_earlier)) { it(); true } },
    later?.let { CustomAccessibilityAction(stringResource(R.string.move_later)) { it(); true } },
)

@Composable
private fun MenuLine() = HorizontalDivider(Modifier.padding(vertical = 4.dp), thickness = 0.5.dp, color = Ink.copy(alpha = 0.18f))
