package io.github.alexdtt.elsewhere.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Choice
import io.github.alexdtt.elsewhere.model.Rules

/** Asks before a rule becomes looser, after the same wait as a distracting app. At night it only says no. */
@Composable
fun ConfirmScreen(
    choice: Choice,
    app: AppEntry?,
    rules: Rules,
    minute: Int,
    onKeep: () -> Unit,
    onChange: () -> Unit,
    clock: () -> Long = SystemClock::elapsedRealtime,
) {
    if (minute in rules.night) return NotAtNight(rules, onKeep)
    val from = describe(choice.from).orEmpty()
    val to = describe(choice.to).orEmpty()
    val change = when {
        app != null -> stringResource(R.string.confirm_app, app.label, from, to)
        choice.key == Rules.NIGHT -> stringResource(R.string.confirm_night, from, to)
        choice.key == Rules.WINDOW_SWITCH -> stringResource(R.string.confirm_window_off)
        else -> stringResource(R.string.confirm_window, from, to)
    }
    val keep = if (app == null && choice.key != Rules.WINDOW_SWITCH) R.string.keep_hours else R.string.keep_app
    AfterWaiting(change, keep, R.string.change, countdown(choice, clock), onKeep, onChange)
}

/** Asks before a saved file replaces the rules, because it may loosen them. */
@Composable
fun RestoreScreen(rules: Rules, minute: Int, onKeep: () -> Unit, onRestore: () -> Unit, clock: () -> Long = SystemClock::elapsedRealtime) =
    if (minute in rules.night) NotAtNight(rules, onKeep)
    else AfterWaiting(stringResource(R.string.confirm_restore), R.string.keep_app, R.string.restore, countdown(Unit, clock), onKeep, onRestore)

@Composable
private fun NotAtNight(rules: Rules, onKeep: () -> Unit) {
    val end = LocalContext.current.clock(rules.night.end)
    Question(stringResource(R.string.night_title), stringResource(R.string.night_reason, end)) {
        MainButton(stringResource(R.string.ok), onKeep)
    }
}

@Composable
private fun AfterWaiting(text: String, keep: Int, change: Int, left: Int, onKeep: () -> Unit, onChange: () -> Unit) =
    Question(stringResource(R.string.sure), text) {
        CountdownText(left, after = "", Modifier.height(100.dp))
        MainButton(stringResource(keep), onKeep)
        Spacer(Modifier.height(8.dp))
        TextButton(onChange, Modifier.fillMaxWidth().height(52.dp), enabled = left == 0) {
            Text(stringResource(change), fontSize = 16.sp)
        }
    }

/** Asks once more before leaving for another home app, where none of the rules apply. */
@Composable
fun LeaveScreen(onStay: () -> Unit, onLeave: () -> Unit) =
    Question(stringResource(R.string.sure), stringResource(R.string.leave_reason)) {
        MainButton(stringResource(R.string.leave_stay), onStay)
        Spacer(Modifier.height(8.dp))
        TextButton(onLeave, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.leave_go), fontSize = 16.sp) }
    }

@Composable
private fun Question(title: String, text: String, answers: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().announced(title).safeDrawingPadding().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
) {
    Text(title, Modifier.semantics { heading() }, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text(
        text, Modifier.padding(top = 16.dp, bottom = 40.dp),
        color = QuietInk, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center,
    )
    answers()
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = Button(
    onClick, modifier.fillMaxWidth().height(52.dp), enabled,
    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.Black),
) { Text(text, fontSize = 16.sp) }
