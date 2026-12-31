package io.github.alexdtt.elsewhere.ui

import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.ClockColor
import io.github.alexdtt.elsewhere.model.ClockFont
import io.github.alexdtt.elsewhere.model.ClockHeight
import io.github.alexdtt.elsewhere.model.ClockSide
import io.github.alexdtt.elsewhere.model.ClockSize
import io.github.alexdtt.elsewhere.model.HomeLook
import java.util.Date

val ClockColor.shown
    get() = when (this) {
        ClockColor.WHITE -> Ink
        ClockColor.BLACK -> Color(0xFF111214)
        ClockColor.SAND -> Color(0xFFF1DDB6)
        ClockColor.GREEN -> Color(0xFFC5E3C1)
        ClockColor.BLUE -> Color(0xFFBCD9F7)
    }

/** Fonts that are part of Android. A phone without the thin one shows its standard one. */
val ClockFont.family: FontFamily
    get() = when (this) {
        ClockFont.STANDARD -> FontFamily.Default
        ClockFont.THIN -> ThinFont
        ClockFont.SERIF -> FontFamily.Serif
    }

private val ThinFont = FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))

val ClockFont.weight get() = if (this == ClockFont.STANDARD) FontWeight.Medium else FontWeight.Normal

private val ClockSize.time
    get() = when (this) {
        ClockSize.SMALL -> 48.sp
        ClockSize.MEDIUM -> 64.sp
        ClockSize.LARGE -> 80.sp
    }

/** Keeps black text readable on a dark photo, as [TextShadow] does for light text on a bright one. */
private val TextGlow = Shadow(Color.White.copy(alpha = 0.5f), Offset.Zero, blurRadius = 8f)

private val ClockSide.alignment
    get() = when (this) {
        ClockSide.LEFT -> AbsoluteAlignment.Left
        ClockSide.CENTER -> Alignment.CenterHorizontally
        ClockSide.RIGHT -> AbsoluteAlignment.Right
    }

/** The time with the date above it. */
@Composable
fun ClockText(now: Long, look: HomeLook, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = Date(now)
    val time = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val style = TextStyle(
        color = look.color.shown, fontFamily = look.font.family, fontWeight = look.font.weight,
        shadow = if (look.color == ClockColor.BLACK) TextGlow else TextShadow,
    )
    Column(modifier, horizontalAlignment = look.side.alignment) {
        if (look.showsDate) Text(
            DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), date).toString(),
            style = style.copy(fontSize = 18.sp, lineHeight = 24.sp),
        )
        Text(DateFormat.format(time, date).toString(), style = style.copy(fontSize = look.size.time, lineHeight = look.size.time * 1.1f))
    }
}

/** Tapping it opens the clock app, for alarms and timers. Holding it offers its style, and moving on from there picks it up. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeClock(
    now: Long,
    look: HomeLook,
    drag: HomeDrag,
    onClick: () -> Unit,
    onCustomise: () -> Unit,
    onPlace: (ClockHeight, ClockSide) -> Unit,
    modifier: Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    if (drag.item != null) menuOpen = false
    // For screen readers, which can't drag.
    val moves = ClockHeight.entries.filter { it != look.height }.map { it.move to (it to look.side) } +
        ClockSide.entries.filter { it != look.side }.map { it.move to (look.height to it) }
    val actions = moves.map { (name, place) -> CustomAccessibilityAction(stringResource(name)) { onPlace(place.first, place.second); true } }
    Box(
        modifier.semantics { customActions = actions }.combinedClickable(
            interactionSource = null, indication = null,
            onClickLabel = stringResource(R.string.show_alarms),
            onLongClickLabel = stringResource(R.string.options),
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                drag.hold(HomeItem.Clock)
                menuOpen = true
            },
            onClick = onClick,
        ),
    ) {
        ClockText(now, look)
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.customise_clock)) }, onClick = { menuOpen = false; onCustomise() })
        }
    }
}

private val ClockHeight.move
    get() = when (this) {
        ClockHeight.TOP -> R.string.move_top
        ClockHeight.MIDDLE -> R.string.move_middle
        ClockHeight.BOTTOM -> R.string.move_bottom
    }

private val ClockSide.move
    get() = when (this) {
        ClockSide.LEFT -> R.string.move_left
        ClockSide.CENTER -> R.string.move_center
        ClockSide.RIGHT -> R.string.move_right
    }
