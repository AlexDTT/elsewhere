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
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Category
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.SearchGroups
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
    onDrag: Drag = {},
) {
    var query by remember { mutableStateOf("") }
    var openGroup by remember { mutableStateOf<Category?>(null) }
    val groupsList = rememberLazyGridState()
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
    BackHandler(enabled = query.isNotEmpty() || openGroup != null) {
        if (query.isNotEmpty()) query = "" else openGroup = null
    }

    Column(Modifier.fillMaxSize().announced(R.string.search).pullDown(onDrag, onClose).safeDrawingPadding()) {
        SearchField(query, { query = it }) {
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
            if (group == null) Groups(groups, groupsList, layout, actions, nameOf, rename, onOpen = { category, at ->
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
private fun SearchField(query: String, onChange: (String) -> Unit, onGo: () -> Unit) = BasicTextField(
    query,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth().padding(16.dp).labelled(stringResource(R.string.search)),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Groups(
    groups: Map<Category, List<AppEntry>>,
    list: LazyGridState,
    layout: HomeLayout,
    actions: AppActions,
    nameOf: @Composable (Category) -> String,
    onRename: (Category) -> Unit,
    /** The second value is the middle of the group's tile on screen. */
    onOpen: (Category, Offset) -> Unit,
    onSettings: () -> Unit,
) = LazyVerticalGrid(
    GridCells.Fixed(2), Modifier.fillMaxSize(), list,
    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    items(groups.keys.toList(), key = { it.name }) { category ->
        var middle by remember { mutableStateOf(Offset.Zero) }
        Column(
            Modifier.onGloballyPositioned { middle = it.boundsInRoot().center }
                .combinedClickable(
                    interactionSource = null, indication = null, role = Role.Button, onLongClickLabel = stringResource(R.string.rename),
                    onLongClick = { onRename(category) }, onClick = { onOpen(category, middle) },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GroupTile(groups.getValue(category), layout, actions)
            Text(
                nameOf(category), Modifier.padding(top = 6.dp),
                fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    item(span = { GridItemSpan(maxLineSpan) }) {
        TextButton(onSettings) { Text(stringResource(R.string.launcher_settings)) }
    }
}

/** Up to four apps to tap directly. With more, the last corner shows small icons and opens the whole group. */
@Composable
private fun GroupTile(apps: List<AppEntry>, layout: HomeLayout, actions: AppActions) {
    val large = if (apps.size > 4) apps.take(3) else apps
    val small = apps.drop(large.size).take(4)
    Pairs(
        large.size + if (small.isEmpty()) 0 else 1,
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp)).background(Ink.copy(alpha = 0.14f)).padding(14.dp),
    ) { index ->
        if (index < large.size) {
            AppItem(large[index], layout, actions) { AppIcon(large[index], 54.dp, description = large[index].spoken) }
        } else {
            Pairs(small.size, Modifier.size(54.dp)) { AppIcon(small[it], 24.dp) }
        }
    }
}

/** Places up to four things in two rows of two. */
@Composable
private fun Pairs(count: Int, modifier: Modifier, content: @Composable (Int) -> Unit) = Column(modifier) {
    for (row in 0..1) Row(Modifier.weight(1f)) {
        for (column in 0..1) Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            val index = row * 2 + column
            if (index < count) content(index) else Spacer(Modifier)
        }
    }
}
