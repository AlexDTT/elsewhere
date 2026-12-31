package io.github.alexdtt.elsewhere.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.ClockColor
import io.github.alexdtt.elsewhere.model.ClockFont
import io.github.alexdtt.elsewhere.model.ClockSize
import io.github.alexdtt.elsewhere.model.HomeLook

/** Changes show in the preview and on the home screen at once. */
@Composable
fun ClockScreen(now: Long, look: HomeLook, background: Background?, onChange: (HomeLook.() -> HomeLook) -> Unit) = Column(
    Modifier.fillMaxSize().announced(R.string.customise_clock).verticalScroll(rememberScrollState()).safeDrawingPadding(),
) {
    Text(
        stringResource(R.string.customise_clock), Modifier.padding(20.dp).semantics { heading() },
        fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold,
    )
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 180.dp).clearView(background, RoundedCornerShape(22.dp)).padding(20.dp),
        contentAlignment = Alignment.Center,
    ) { ClockText(now, look) }
    Heading(R.string.size)
    Choices(ClockSize.entries, look.size, { onChange { copy(size = it) } }) { Label(it.title) }
    Heading(R.string.color)
    Choices(ClockColor.entries, look.color, { onChange { copy(color = it) } }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(it.shown).border(1.dp, Ink.copy(alpha = 0.4f), CircleShape))
            Spacer(Modifier.height(6.dp))
            Label(it.title, small = true)
        }
    }
    Heading(R.string.font)
    Choices(ClockFont.entries, look.font, { onChange { copy(font = it) } }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("12", fontSize = 26.sp, fontFamily = it.family, fontWeight = it.weight)
            Label(it.title, small = true)
        }
    }
    Spacer(Modifier.height(28.dp))
    Section { ToggleRow(R.string.shows_date, look.showsDate) { onChange { copy(showsDate = it) } } }
    Spacer(Modifier.height(28.dp))
}

/** A row of choices next to each other. The one in use is lighter. */
@Composable
private fun <T> Choices(all: List<T>, current: T, onChoose: (T) -> Unit, content: @Composable (T) -> Unit) = Section {
    Row(Modifier.fillMaxWidth().padding(4.dp).selectableGroup(), Arrangement.spacedBy(4.dp)) {
        all.forEach { choice ->
            val isCurrent = choice == current
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (isCurrent) Ink.copy(alpha = 0.22f) else Color.Transparent)
                    .selectable(isCurrent, role = Role.RadioButton) { onChoose(choice) }.heightIn(min = 48.dp).padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { content(choice) }
        }
    }
}

@Composable
private fun Label(@StringRes text: Int, small: Boolean = false) =
    Text(stringResource(text), fontSize = if (small) 13.sp else 16.sp, textAlign = TextAlign.Center, maxLines = 1)

private val ClockSize.title
    get() = when (this) {
        ClockSize.SMALL -> R.string.clock_small
        ClockSize.MEDIUM -> R.string.clock_medium
        ClockSize.LARGE -> R.string.clock_large
    }

private val ClockColor.title
    get() = when (this) {
        ClockColor.WHITE -> R.string.color_white
        ClockColor.BLACK -> R.string.color_black
        ClockColor.SAND -> R.string.color_sand
        ClockColor.GREEN -> R.string.color_green
        ClockColor.BLUE -> R.string.color_blue
    }

private val ClockFont.title
    get() = when (this) {
        ClockFont.STANDARD -> R.string.font_standard
        ClockFont.THIN -> R.string.font_thin
        ClockFont.SERIF -> R.string.font_serif
    }
