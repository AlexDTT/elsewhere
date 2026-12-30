package io.github.alexdtt.elsewhere.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Group
import io.github.alexdtt.elsewhere.model.Guess
import io.github.alexdtt.elsewhere.model.Hours
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.SetupStep

class SetupActions(
    val next: () -> Unit,
    val select: (AppEntry, Boolean) -> Unit,
    val group: (AppEntry, Group) -> Unit,
    val night: (Hours) -> Unit,
    val hides: (Boolean) -> Unit,
    val idea: (Int, String) -> Unit,
    /** Uses a file saved on another phone in place of all this. */
    val restore: () -> Unit,
    /** True when Android should ask for the home app right after. */
    val finish: (chooseHome: Boolean) -> Unit,
)

/** One decision per screen, shown once. */
@Composable
fun SetupScreen(
    setup: Setup,
    apps: List<AppEntry>,
    ideas: List<String>,
    isHomeApp: () -> Boolean,
    actions: SetupActions,
    clock: () -> Long = SystemClock::elapsedRealtime,
) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    val steps = setup.steps(apps)
    Dots(steps.size, steps.indexOf(setup.step))
    AnimatedContent(
        setup.step, Modifier.weight(1f),
        transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            (fadeIn(tween(260, delayMillis = 60)) + slideInHorizontally(tween(320)) { way * it / 6 }) togetherWith
                (fadeOut(tween(120)) + slideOutHorizontally(tween(320)) { -way * it / 6 }) using null
        },
        label = "setup",
    ) { step ->
        when (step) {
            SetupStep.WELCOME -> Page(
                R.string.setup_welcome, null, R.string.setup_start, actions.next,
                other = { TextButton(actions.restore, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.setup_restore), fontSize = 16.sp) } },
            ) {
                Point(R.string.setup_pause, R.string.setup_pause_text)
                Point(R.string.setup_nights, R.string.setup_nights_text)
                Point(R.string.setup_private, R.string.setup_private_text)
                Text(stringResource(R.string.setup_promise), Modifier.padding(top = 12.dp), color = QuietInk, fontSize = 15.sp, lineHeight = 22.sp)
            }
            SetupStep.APPS -> Page(
                R.string.setup_apps, R.string.setup_apps_text, R.string.setup_continue, actions.next,
                enabled = apps.isNotEmpty(), scrolls = false,
            ) { AppChoice(setup, apps, actions) }
            SetupStep.NIGHT -> Page(R.string.setup_nights, R.string.setup_night_text, R.string.setup_continue, actions.next) {
                NightChoice(setup, actions)
            }
            SetupStep.IDEAS -> Page(
                R.string.setup_ideas, R.string.setup_ideas_text,
                if (ideas.all { it.isBlank() }) R.string.setup_skip else R.string.setup_continue, actions.next,
            ) {
                Section(Modifier) {
                    ideas.forEachIndexed { index, idea ->
                        if (index > 0) Separator()
                        IdeaRow(idea) { actions.idea(index, it) }
                    }
                }
            }
            SetupStep.TRY -> Page(R.string.setup_try, R.string.setup_try_text, R.string.setup_got_it, actions.next) {
                val app = apps.firstOrNull(setup::isSelected)
                if (app != null) Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Pause(app, opensToday = 0, idea = ideas.firstOrNull { it.isNotBlank() }?.trim(), left = countdown(app.id, clock))
                }
            }
            SetupStep.HOME -> {
                val isHome = remember { isHomeApp() }
                Page(
                    if (isHome) R.string.setup_ready else R.string.setup_home,
                    if (isHome) null else R.string.setup_home_text,
                    if (isHome) R.string.setup_done else R.string.choose_launcher, { actions.finish(!isHome) },
                    enabled = apps.isNotEmpty(),
                    other = { if (!isHome) TextButton({ actions.finish(false) }, Modifier.fillMaxWidth().height(52.dp), enabled = apps.isNotEmpty()) {
                        Text(stringResource(R.string.setup_later), fontSize = 16.sp)
                    } },
                ) {
                    Point(R.string.setup_find, R.string.setup_find_text)
                    Point(R.string.setup_place, R.string.setup_place_text)
                    Point(R.string.setup_change, R.string.setup_change_text)
                }
            }
        }
    }
}

/** Where in the setup this is. The current dot is wider. */
@Composable
private fun Dots(count: Int, current: Int) = Row(
    Modifier.fillMaxWidth().labelled(stringResource(R.string.setup_step, current + 1, count)).padding(top = 20.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
) {
    repeat(count) { index ->
        val width by animateDpAsState(if (index == current) 20.dp else 6.dp, tween(260), label = "dot")
        Box(Modifier.width(width).height(6.dp).background(Ink.copy(alpha = if (index == current) 0.9f else 0.3f), CircleShape))
    }
}

@Composable
private fun Page(
    title: Int,
    text: Int?,
    button: Int,
    onButton: () -> Unit,
    enabled: Boolean = true,
    scrolls: Boolean = true,
    other: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize().announced(title).padding(horizontal = 24.dp)) {
    Text(stringResource(title), Modifier.padding(top = 32.dp).semantics { heading() }, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
    if (text != null) Text(stringResource(text), Modifier.padding(top = 12.dp), color = QuietInk, fontSize = 16.sp, lineHeight = 23.sp)
    Column(
        Modifier.weight(1f).fillMaxWidth().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(top = 24.dp),
        content = content,
    )
    MainButton(stringResource(button), onButton, Modifier.padding(top = 12.dp), enabled)
    other()
    Box(Modifier.height(20.dp))
}

@Composable
private fun Point(title: Int, text: Int) = Column(Modifier.padding(bottom = 20.dp)) {
    Text(stringResource(title), fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    Text(stringResource(text), Modifier.padding(top = 2.dp), color = QuietInk, fontSize = 15.sp, lineHeight = 22.sp)
}

/** Apps keep their place when tapped. The ones that surely don't distract are folded away, but can still be selected. */
@Composable
private fun AppChoice(setup: Setup, apps: List<AppEntry>, actions: SetupActions) {
    val guesses = remember(apps) { apps.groupBy(Setup::guess) }
    val calm = guesses[Guess.CALM].orEmpty()
    var showsCalm by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        fun heading(text: Int) = item(key = text) {
            Text(
                stringResource(text), Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
                color = QuietInk, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            )
        }
        fun rows(part: List<AppEntry>, isFirst: Boolean = true) = itemsIndexed(part, key = { _, app -> app.id }) { index, app ->
            val top = if (isFirst && index == 0) CORNER else 0.dp
            val bottom = if (index == part.lastIndex) CORNER else 0.dp
            Section(Modifier.padding(bottom = if (index == part.lastIndex) 20.dp else 0.dp), RoundedCornerShape(top, top, bottom, bottom)) {
                if (!isFirst || index > 0) Separator(start = 72.dp)
                AppChoiceRow(app, setup.group(app), { actions.select(app, it) }, { actions.group(app, it) })
            }
        }
        for ((title, guess) in listOf(R.string.setup_suggested to Guess.DISTRACTING, R.string.setup_decide to Guess.UNSURE)) {
            val part = guesses[guess] ?: continue
            heading(title)
            rows(part)
        }
        if (calm.isEmpty()) return@LazyColumn
        heading(R.string.setup_calm)
        item(key = Guess.CALM) {
            val bottom = if (showsCalm) 0.dp else CORNER
            Section(Modifier.padding(bottom = if (showsCalm) 0.dp else 20.dp), RoundedCornerShape(CORNER, CORNER, bottom, bottom)) {
                CalmRow(calm, showsCalm) { showsCalm = !showsCalm }
            }
        }
        if (showsCalm) rows(calm, isFirst = false)
    }
}

/** Stands for all the apps nobody has to think about. Tapping it shows them. */
@Composable
private fun CalmRow(apps: List<AppEntry>, isOpen: Boolean, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, tween(240), label = "arrow")
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .semantics { if (isOpen) collapse { onClick(); true } else expand { onClick(); true } }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.padding(end = 14.dp), horizontalArrangement = Arrangement.spacedBy((-10).dp)) { apps.take(3).forEach { AppIcon(it, 30.dp) } }
        Text(pluralStringResource(R.plurals.setup_calm_apps, apps.size, apps.size), Modifier.weight(1f), fontSize = 16.sp)
        Text("▾", Modifier.graphicsLayer { rotationZ = turn }.clearAndSetSemantics {}, color = QuietInk, fontSize = 16.sp)
    }
}

@Composable
private fun AppChoiceRow(app: AppEntry, group: Group, onSelect: (Boolean) -> Unit, onGroup: (Group) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(group != Group.NORMAL, role = Role.Checkbox, onValueChange = onSelect).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    AppIcon(app, 40.dp)
    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
        Text(app.label, Modifier.spokenAs(app), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (group != Group.NORMAL) GroupLabel(group, onGroup)
    }
    Checkbox(
        group != Group.NORMAL, onCheckedChange = null, modifier = Modifier.size(24.dp),
        colors = CheckboxDefaults.colors(checkedColor = Ink, checkmarkColor = Color.Black, uncheckedColor = QuietInk),
    )
}

/** What happens to a selected app. Tapping it offers the other groups. */
@Composable
private fun GroupLabel(group: Group, onGroup: (Group) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clickable(role = Role.DropdownList) { menuOpen = true }.padding(top = 4.dp, bottom = 6.dp, end = 12.dp)) {
            Text(stringResource(group.title), color = QuietInk, fontSize = 14.sp)
            Text("▾", Modifier.padding(start = 4.dp).clearAndSetSemantics {}, color = QuietInk, fontSize = 14.sp)
        }
        GroupMenu(menuOpen, hasWindow = false, { menuOpen = false }, onGroup)
    }
}

@Composable
private fun NightChoice(setup: Setup, actions: SetupActions) {
    Section(Modifier) {
        ToggleRow(R.string.setup_hide, setup.hidesAtNight, actions.hides)
        if (setup.hidesAtNight) {
            Separator()
            HoursRows(setup.night, actions.night)
        }
    }
}
