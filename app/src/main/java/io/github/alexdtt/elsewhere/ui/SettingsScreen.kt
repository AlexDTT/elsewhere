package io.github.alexdtt.elsewhere.ui

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.IDEA_LENGTH
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.Undo
import java.util.Calendar

val Group.title
    @StringRes get() = when (this) {
        Group.NORMAL -> R.string.group_normal
        Group.SHORT_WAIT -> R.string.group_short_wait
        Group.MESSAGING -> R.string.group_messaging
        Group.SCROLLING -> R.string.group_scrolling
        Group.BROWSER -> R.string.group_browser
    }

private val Group.summary
    @StringRes get() = when (this) {
        Group.NORMAL -> R.string.group_normal_summary
        Group.SHORT_WAIT -> R.string.group_short_wait_summary
        Group.MESSAGING -> R.string.group_messaging_summary
        Group.SCROLLING -> R.string.group_scrolling_summary
        Group.BROWSER -> R.string.group_browser_summary
    }

@Composable
fun SettingsScreen(
    apps: List<AppEntry>,
    rules: Rules,
    groupOf: (AppEntry) -> Group,
    onNight: (Hours) -> Unit,
    onWindow: (Hours) -> Unit,
    onHasWindow: (Boolean) -> Unit,
    onGroup: (AppEntry, Group) -> Unit,
    now: Long,
    realNow: Long,
    onUndo: (String) -> Unit,
    ideas: List<String>,
    onIdea: (Int, String) -> Unit,
    startsTyping: Boolean,
    onStartsTyping: (Boolean) -> Unit,
    showsNames: Boolean,
    onShowsNames: (Boolean) -> Unit,
    showsAppNames: Boolean,
    onShowsAppNames: (Boolean) -> Unit,
    onCustomiseClock: () -> Unit,
    hasPhoto: Boolean,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onWallpaper: () -> Unit,
    onChooseLauncher: () -> Unit,
    onSaveSetup: () -> Unit,
    onRestoreSetup: () -> Unit,
    onPage: (String) -> Unit,
    list: LazyListState = rememberLazyListState(),
) {
    val undoNote: @Composable (String) -> Unit = { key ->
        rules.undo[key]?.let { UndoNote(it, ends = now + it.until - realNow) { onUndo(key) } }
    }
    LazyColumn(state = list, modifier = Modifier.fillMaxSize().announced(R.string.settings).safeDrawingPadding()) {
        item {
            Text(stringResource(R.string.settings), Modifier.padding(20.dp).semantics { heading() }, fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold)
            Section { ActionRow(R.string.choose_launcher, onChooseLauncher) }
            Text(
                stringResource(R.string.settings_delay), Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                color = QuietInk, fontSize = 14.sp, lineHeight = 20.sp,
            )
            Heading(R.string.night)
            Summary(if (rules.night.start == rules.night.end) R.string.night_never else R.string.night_summary)
            Section {
                HoursRows(rules.night, onNight)
                undoNote(Rules.NIGHT)
            }
            Heading(R.string.window)
            Summary(if (rules.hasWindow) R.string.window_summary else R.string.window_off)
            Section {
                ToggleRow(R.string.window_switch, rules.hasWindow, onHasWindow)
                undoNote(Rules.WINDOW_SWITCH)
                if (rules.hasWindow) {
                    Separator()
                    HoursRows(rules.window, onWindow)
                    undoNote(Rules.WINDOW)
                }
            }
            Heading(R.string.ideas)
            Summary(R.string.ideas_summary)
            Section {
                ideas.forEachIndexed { index, idea ->
                    if (index > 0) Separator()
                    IdeaRow(idea) { onIdea(index, it) }
                }
            }
            Heading(R.string.home_look)
            Section {
                ActionRow(R.string.customise_clock, onCustomiseClock)
                Separator()
                ToggleRow(R.string.shows_app_names, showsAppNames, onShowsAppNames)
            }
            Heading(R.string.search)
            Summary(R.string.search_summary)
            Section {
                ToggleRow(R.string.starts_typing, startsTyping, onStartsTyping)
                Separator()
                ToggleRow(R.string.shows_names, showsNames, onShowsNames)
            }
            Heading(R.string.background)
            Summary(R.string.wallpaper_summary)
            Section {
                ActionRow(R.string.choose_photo, onChoosePhoto)
                if (hasPhoto) Separator()
                if (hasPhoto) ActionRow(R.string.remove_photo, onRemovePhoto)
                Separator()
                ActionRow(R.string.use_as_wallpaper, onWallpaper)
            }
            Heading(R.string.backup)
            Summary(R.string.backup_summary)
            Section {
                ActionRow(R.string.save_setup, onSaveSetup)
                Separator()
                ActionRow(R.string.restore_setup, onRestoreSetup)
            }
            Heading(R.string.apps)
        }
        itemsIndexed(apps, key = { _, app -> app.id }) { index, app ->
            val top = if (index == 0) CORNER else 0.dp
            val bottom = if (index == apps.lastIndex) CORNER else 0.dp
            Section(shape = RoundedCornerShape(top, top, bottom, bottom)) {
                if (index > 0) Separator(start = 72.dp)
                AppSetting(app, groupOf(app), rules.hasWindow) { onGroup(app, it) }
                undoNote(Rules.appKey(app.packageName))
            }
        }
        item {
            Heading(R.string.about)
            Summary(R.string.about_summary)
            Section {
                VersionRow()
                Separator()
                ActionRow(R.string.source_code) { onPage(PROJECT) }
                Separator()
                ActionRow(R.string.report_problem) { onPage("$PROJECT/issues/new") }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

val CORNER = 16.dp

private const val PROJECT = "https://github.com/AlexDTT/elsewhere"

@Composable
private fun VersionRow() {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(stringResource(R.string.version), Modifier.weight(1f), fontSize = 16.sp)
        Text(version, color = QuietInk, fontSize = 16.sp)
    }
}

@Composable
fun Section(
    modifier: Modifier = Modifier.padding(horizontal = 16.dp),
    shape: Shape = RoundedCornerShape(CORNER),
    content: @Composable ColumnScope.() -> Unit,
) =
    Column(modifier.fillMaxWidth().clip(shape).background(Ink.copy(alpha = 0.1f)), content = content)

@Composable
fun Separator(start: Dp = 16.dp) =
    HorizontalDivider(Modifier.padding(start = start), thickness = 0.5.dp, color = Ink.copy(alpha = 0.18f))

@Composable
private fun ActionRow(@StringRes text: Int, onClick: () -> Unit) = Text(
    stringResource(text),
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
    fontSize = 16.sp,
)

@Composable
fun IdeaRow(saved: String, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(saved) }
    val style = TextStyle(color = Ink, fontSize = 16.sp, lineHeight = 24.sp)
    BasicTextField(
        text,
        onValueChange = { text = it.take(IDEA_LENGTH); onChange(text) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
    ) { field ->
        Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (text.isEmpty()) Text(stringResource(R.string.idea_example), color = QuietInk, style = style)
            field()
        }
    }
}

@Composable
fun Heading(@StringRes text: Int) =
    Text(stringResource(text), Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 6.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Summary(@StringRes text: Int) = Text(
    stringResource(text), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
    color = QuietInk, fontSize = 14.sp, lineHeight = 20.sp,
)

@Composable
private fun TimeRow(@StringRes label: Int, time: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(stringResource(label), Modifier.weight(1f), fontSize = 16.sp)
        Text(time, color = QuietInk, fontSize = 16.sp)
    }
}

@Composable
private fun AppSetting(app: AppEntry, group: Group, hasWindow: Boolean, onGroup: (Group) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { menuOpen = true }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app, 40.dp)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(app.label, Modifier.spokenAs(app), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(group.title), color = if (group == Group.NORMAL) QuietInk else Ink, fontSize = 13.sp)
            }
        }
        GroupMenu(menuOpen, hasWindow, { menuOpen = false }, onGroup)
    }
}

/** The groups an app can be in, each with what it does. */
@Composable
fun GroupMenu(open: Boolean, hasWindow: Boolean, onClose: () -> Unit, onGroup: (Group) -> Unit) =
    DropdownMenu(open, onDismissRequest = onClose, offset = DpOffset(16.dp, 0.dp)) {
        Group.entries.forEach { choice ->
            val summary = if (choice == Group.SCROLLING && !hasWindow) R.string.group_scrolling_off else choice.summary
            DropdownMenuItem(
                text = {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text(stringResource(choice.title), fontSize = 16.sp)
                        Text(stringResource(summary), color = QuietInk, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                },
                onClick = { onClose(); onGroup(choice) },
            )
        }
    }

/** A setting that is on or off. */
@Composable
fun ToggleRow(@StringRes label: Int, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(label), Modifier.weight(1f), fontSize = 16.sp)
    Switch(
        on, onCheckedChange = null,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.Black, checkedTrackColor = Ink,
            uncheckedThumbColor = QuietInk, uncheckedTrackColor = Color.Transparent, uncheckedBorderColor = QuietInk,
        ),
    )
}

@Composable
fun HoursRows(hours: Hours, onChange: (Hours) -> Unit) {
    val context = LocalContext.current
    TimeRow(R.string.from, context.clock(hours.start)) { context.pickTime(hours.start) { onChange(hours.copy(start = it)) } }
    Separator()
    TimeRow(R.string.to, context.clock(hours.end)) { context.pickTime(hours.end) { onChange(hours.copy(end = it)) } }
}

/** A stored setting in words: a time range or a group. */
@Composable
fun describe(value: String): String? {
    val context = LocalContext.current
    val group = Group.entries.find { it.name == value }
    return if (group != null) stringResource(group.title)
    else if (value == Rules.ON || value == Rules.OFF) stringResource(if (value == Rules.ON) R.string.on else R.string.off)
    else Hours.parse(value)?.let { "${context.clock(it.start)} – ${context.clock(it.end)}" }
}

@Composable
private fun UndoNote(undo: Undo, ends: Long, onUndo: () -> Unit) {
    val before = describe(undo.value) ?: return
    val time = DateUtils.formatDateTime(LocalContext.current, ends, DateUtils.FORMAT_SHOW_TIME)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.undo_note, before, time), Modifier.weight(1f),
            color = QuietInk, fontSize = 14.sp, lineHeight = 20.sp,
        )
        TextButton(onUndo) { Text(stringResource(R.string.undo)) }
    }
}

fun Context.clock(minute: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
    }
    return DateFormat.getTimeFormat(this).format(time.time)
}

private fun Context.pickTime(minute: Int, onPicked: (Int) -> Unit) = TimePickerDialog(
    this, { _, hour, min -> onPicked(hour * 60 + min) }, minute / 60, minute % 60, DateFormat.is24HourFormat(this),
).show()
