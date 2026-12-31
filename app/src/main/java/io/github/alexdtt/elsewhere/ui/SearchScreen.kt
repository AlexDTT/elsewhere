package io.github.alexdtt.elsewhere.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.nextPlace
import io.github.alexdtt.elsewhere.model.placeTiles
import io.github.alexdtt.elsewhere.model.searchByLabel

private val fieldStyle = TextStyle(color = Ink, fontSize = 17.sp, lineHeight = 24.sp)

private val Category.title
    @StringRes get() = when (this) {
        Category.MONEY -> R.string.category_money
        Category.TRAVEL -> R.string.category_travel
        Category.HEALTH -> R.string.category_health
        Category.PHOTOS -> R.string.category_photos
        Category.PLAY -> R.string.category_play
        Category.ENTERTAINMENT -> R.string.category_entertainment
        Category.SOCIAL -> R.string.category_social
        Category.WORK -> R.string.category_work
        Category.TOOLS -> R.string.category_tools
        Category.OTHER -> R.string.category_other
    }

/** Apps in groups, or matching apps while typing. The keyboard's Go key opens the first match, which is marked. */
@Composable
fun SearchScreen(
    apps: List<AppEntry>,
    layout: HomeLayout,
    actions: AppActions,
    searchGroups: SearchGroups,
    onSettings: () -> Unit,
    onClose: () -> Unit,
    onMove: (AppEntry, Category) -> Unit,
    onRename: (Category, String) -> Unit,
    onResize: (Category, TileSize) -> Unit,
    /** False while search still follows the finger or is on its way out. */
    isOpen: Boolean = true,
    onDrag: Drag = {},
    widgets: HomeWidgets = HomeWidgets(),
    /** Puts a group or widget right before the one with the last value as its ID, or at the end. */
    onPlace: (String, String?) -> Unit = { _, _ -> },
) {
    var query by remember { mutableStateOf("") }
    var openGroup by remember { mutableStateOf<Category?>(null) }
    val groupsScroll = rememberScrollState()
    val field = remember { FocusRequester() }
    var area by remember { mutableStateOf(Rect.Zero) }
    var tile by remember { mutableStateOf(TransformOrigin.Center) }
    val results = remember(apps, query) { searchByLabel(apps, query) { it.label } }
    val groups = remember(apps, searchGroups.moved) { apps.groupBy(searchGroups::of).toSortedMap() }
    var renaming by remember { mutableStateOf<Category?>(null) }
    val focus = LocalFocusManager.current
    val rename: (Category) -> Unit = {
        focus.clearFocus() // Or the keyboard would stay for the search field afterwards.
        renaming = it
    }
    val nameOf: @Composable (Category) -> String = { searchGroups.names[it] ?: stringResource(it.title) }
    val actions = actions.copy(groups = GroupChoice(searchGroups::of, nameOf, onMove))
    LaunchedEffect(groups.keys) { openGroup = openGroup?.takeIf { it in groups } } // Its last app was moved away.
    LaunchedEffect(isOpen) {
        if (!isOpen) focus.clearFocus() else if (searchGroups.startsTyping) field.requestFocus()
    }
    BackHandler(enabled = query.isNotEmpty() || openGroup != null) {
        if (query.isNotEmpty()) query = "" else openGroup = null
    }

    Column(Modifier.fillMaxSize().announced(R.string.search).pullDown(onDrag, onClose).safeDrawingPadding()) {
        SearchField(query, { query = it }, field) {
            if (query.isNotBlank()) results.firstOrNull()?.let { actions.open(it, null) }
        }
        if (query.isNotBlank()) key(query) { AppGrid(results, layout, actions, marksFirst = true) } // Starts at the top again.
        else AnimatedContent(
            openGroup, Modifier.onGloballyPositioned { area = it.boundsInRoot() },
            transitionSpec = {
                // A group grows out of its tile and shrinks back into it.
                if (targetState != null) (fadeIn(tween(200)) + scaleIn(tween(280), 0.4f, tile)) togetherWith fadeOut(tween(140)) using null
                else fadeIn(tween(240)) togetherWith (fadeOut(tween(180)) + scaleOut(tween(240), 0.4f, tile)) using null
            },
            label = "group",
        ) { group ->
            if (group == null) Groups(groups, searchGroups, groupsScroll, layout, actions, nameOf, rename, onResize, widgets, onPlace, onOpen = { category, at ->
                focus.clearFocus()
                if (!area.isEmpty) tile = TransformOrigin((at.x - area.left) / area.width, (at.y - area.top) / area.height)
                openGroup = category
            }, onSettings)
            // Apps take their own taps, so only the empty places close the group.
            else Column(Modifier.fillMaxSize().announced(nameOf(group)).pointerInput(Unit) { detectTapGestures { openGroup = null } }) {
                Text(
                    nameOf(group),
                    Modifier.padding(start = 16.dp, end = 16.dp).renamed { rename(group) }.padding(horizontal = 8.dp).padding(bottom = 8.dp)
                        .semantics { heading() },
                    fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                AppGrid(groups[group].orEmpty(), layout, actions)
            }
        }
    }
    renaming?.let { group ->
        RenameDialog(searchGroups.names[group].orEmpty(), stringResource(group.title), onClose = { renaming = null }) { onRename(group, it) }
    }
}

/** Holding a group's name changes it. A tap does nothing here, so it doesn't close the group by accident. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.renamed(onRename: () -> Unit) = combinedClickable(
    interactionSource = null, indication = null, onLongClickLabel = stringResource(R.string.rename), onLongClick = onRename, onClick = {},
)

/** The original name shows when the field is empty, which is also how to get it back. */
@Composable
private fun RenameDialog(name: String, original: String, onClose: () -> Unit, onRename: (String) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    val focus = remember { FocusRequester() }
    fun save() {
        onRename(text.text)
        onClose()
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Panel,
        shape = RoundedCornerShape(26.dp),
        title = { Text(stringResource(R.string.group_name), fontSize = 20.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            BasicTextField(
                text, { if (it.text.length <= SearchGroups.NAME_LENGTH) text = it }, Modifier.fillMaxWidth().focusRequester(focus).labelled(stringResource(R.string.group_name)),
                singleLine = true, textStyle = fieldStyle, cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            ) { field ->
                Box(Modifier.background(Ink.copy(alpha = 0.1f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (text.text.isEmpty()) Text(original, color = QuietInk, style = fieldStyle)
                    field()
                }
            }
            LaunchedEffect(Unit) { focus.requestFocus() } // In here, because the window comes a moment after this function.
        },
        confirmButton = { TextButton(::save) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel), color = QuietInk) } },
    )
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, focus: FocusRequester, onGo: () -> Unit) = BasicTextField(
    query,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus).labelled(stringResource(R.string.search)),
    singleLine = true,
    textStyle = fieldStyle,
    cursorBrush = SolidColor(Ink),
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
    keyboardActions = KeyboardActions(onGo = { onGo() }),
) { field ->
    Box(Modifier.background(Ink.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (query.isEmpty()) Text(stringResource(R.string.search), color = QuietInk, style = fieldStyle)
        field()
    }
}

@Composable
private fun AppGrid(apps: List<AppEntry>, layout: HomeLayout, actions: AppActions, marksFirst: Boolean = false) {
    val bestMatch = stringResource(R.string.best_match)
    if (apps.isEmpty()) return Text(stringResource(R.string.no_results), Modifier.padding(24.dp), color = QuietInk)
    LazyVerticalGrid(
        GridCells.Fixed(HomeLayout.COLUMNS), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(apps, key = { _, app -> app.id }) { index, app ->
            val mark = Modifier.background(Ink.copy(alpha = 0.18f), RoundedCornerShape(16.dp)).semantics { stateDescription = bestMatch }
            LabelledApp(app, layout, actions, if (marksFirst && index == 0) mark else Modifier)
        }
    }
}

private val TileGap = 20.dp
private val TileRowGap = 14.dp
private val NameGap = 6.dp
private val NameHeight = 18.sp

/** There are only a few groups, so nothing is gained by building them while scrolling. */
@Composable
private fun Groups(
    groups: Map<Category, List<AppEntry>>,
    searchGroups: SearchGroups,
    scroll: ScrollState,
    layout: HomeLayout,
    actions: AppActions,
    nameOf: @Composable (Category) -> String,
    onRename: (Category) -> Unit,
    onResize: (Category, TileSize) -> Unit,
    widgets: HomeWidgets,
    onPlace: (String, String?) -> Unit,
    /** The second value is the middle of the group's tile on screen. */
    onOpen: (Category, Offset) -> Unit,
    onSettings: () -> Unit,
) {
    val focus = LocalFocusManager.current
    // Looking through the groups needs the room the keyboard takes.
    LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress) focus.clearFocus() }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 24.dp, vertical = 4.dp)) {
        val tiles = searchGroups.tiles(groups.keys.mapTo(HashSet()) { it.name } + widgets.shown.keys)
        val byName = groups.keys.associateBy { it.name }
        val sizes = tiles.map { id -> byName[id]?.let(searchGroups::size) ?: HomeWidget.parse(id)?.size ?: TileSize.SMALL }
        fun moves(id: String): Moves {
            val index = tiles.indexOf(id)
            fun to(later: Boolean) = nextPlace(sizes, index, later)?.let { place -> { onPlace(id, (tiles - id).getOrNull(place)) } }
            return Moves(to(later = false), to(later = true))
        }
        TileGrid(sizes, searchGroups.showsNames) {
            tiles.forEach { id ->
                val category = byName[id]
                val widget = HomeWidget.parse(id)
                if (widget != null) key(widget.number) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        WidgetTile(widget, moves(id), widgets, Modifier.fillMaxWidth().weight(1f), Modifier.background(Ink.copy(alpha = 0.14f)))
                        // The widget itself already says its name.
                        if (searchGroups.showsNames) TileName(widgets.shown.getValue(id), Modifier.clearAndSetSemantics {})
                    }
                }
                if (category != null) key(category) {
                    GroupItem(
                        groups.getValue(category), moves(id), searchGroups.size(category), nameOf(category), searchGroups.showsNames, layout, actions,
                        onRename = { onRename(category) }, onResize = { onResize(category, it) }, onOpen = { onOpen(category, it) },
                    )
                }
            }
        }
        TextButton(widgets.add, Modifier.fillMaxWidth().padding(top = TileRowGap)) { Text(stringResource(R.string.add_widget)) }
        TextButton(onSettings, Modifier.fillMaxWidth()) { Text(stringResource(R.string.launcher_settings)) }
    }
}

/** Two columns of squares. Larger tiles cover the gaps between the squares they take. */
@Composable
private fun TileGrid(sizes: List<TileSize>, showsNames: Boolean, tiles: @Composable () -> Unit) {
    val spots = remember(sizes) { placeTiles(sizes) }
    Layout(tiles, Modifier.fillMaxWidth()) { measurables, limits ->
        val gap = TileGap.roundToPx()
        val rowGap = (if (showsNames) TileRowGap else TileGap).roundToPx()
        val width = (limits.maxWidth - gap * (TileSize.ACROSS - 1)) / TileSize.ACROSS
        val height = width + if (showsNames) NameGap.roundToPx() + NameHeight.roundToPx() else 0
        val placeables = measurables.mapIndexed { index, tile ->
            val size = sizes[index]
            tile.measure(Constraints.fixed(size.columns * (width + gap) - gap, size.rows * (height + rowGap) - rowGap))
        }
        val rows = spots.indices.maxOfOrNull { spots[it].row + sizes[it].rows } ?: 0
        layout(limits.maxWidth, (rows * (height + rowGap) - rowGap).coerceAtLeast(0)) {
            placeables.forEachIndexed { index, tile ->
                tile.placeRelative(spots[index].column * (width + gap), spots[index].row * (height + rowGap))
            }
        }
    }
}

/** A tap opens the group. Holding its name or a free spot of its tile changes its size, name or place. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupItem(
    apps: List<AppEntry>,
    moves: Moves,
    size: TileSize,
    name: String,
    showsName: Boolean,
    layout: HomeLayout,
    actions: AppActions,
    onRename: () -> Unit,
    onResize: (TileSize) -> Unit,
    onOpen: (Offset) -> Unit,
) {
    var middle by remember { mutableStateOf(Offset.Zero) }
    var menuOpen by remember { mutableStateOf(false) }
    var choosesSize by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Box {
        Column(
            Modifier.onGloballyPositioned { middle = it.boundsInRoot().center }
                .then(if (showsName) Modifier else Modifier.semantics { contentDescription = name })
                .combinedClickable(
                    interactionSource = null, indication = null, role = Role.Button, onLongClickLabel = stringResource(R.string.options),
                    onLongClick = {
                        focus.clearFocus()
                        choosesSize = false
                        menuOpen = true
                    },
                    onClick = { onOpen(middle) },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GroupTile(apps, size, layout, actions, Modifier.fillMaxWidth().weight(1f))
            if (showsName) TileName(name)
        }
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = DpOffset(16.dp, 0.dp)) {
            if (choosesSize) TileSize.entries.forEach { choice ->
                MenuChoice(stringResource(choice.title), isCurrent = choice == size) { menuOpen = false; onResize(choice) }
            } else {
                DropdownMenuItem(text = { Text(stringResource(R.string.size)) }, onClick = { choosesSize = true })
                DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menuOpen = false; onRename() })
                MoveChoices(moves) { menuOpen = false }
            }
        }
    }
}

@Composable
private fun TileName(name: String, modifier: Modifier = Modifier) = Text(
    name, modifier.padding(top = NameGap),
    fontSize = 13.sp, lineHeight = NameHeight, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

/** Four apps to tap directly for each square. With more, the last corner shows small icons and opens the whole group. */
@Composable
private fun GroupTile(apps: List<AppEntry>, size: TileSize, layout: HomeLayout, actions: AppActions, modifier: Modifier) {
    val columns = size.columns * 2
    val rows = size.rows * 2
    val large = if (apps.size > columns * rows) apps.take(columns * rows - 1) else apps
    val small = apps.drop(large.size).take(4)
    IconCells(
        columns, rows, large.size + if (small.isEmpty()) 0 else 1,
        modifier.clip(RoundedCornerShape(26.dp)).background(Ink.copy(alpha = 0.14f)).padding(14.dp),
    ) { index ->
        if (index < large.size) {
            AppItem(large[index], layout, actions) { AppIcon(large[index], 54.dp, description = large[index].spoken) }
        } else {
            IconCells(2, 2, small.size, Modifier.size(54.dp)) { AppIcon(small[it], 24.dp) }
        }
    }
}

/** Places things in rows of equal cells, from the top left. */
@Composable
private fun IconCells(columns: Int, rows: Int, count: Int, modifier: Modifier, content: @Composable (Int) -> Unit) = Column(modifier) {
    for (row in 0 until rows) Row(Modifier.weight(1f)) {
        for (column in 0 until columns) Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            val index = row * columns + column
            if (index < count) content(index) else Spacer(Modifier)
        }
    }
}
