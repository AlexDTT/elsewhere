package io.github.alexdtt.elsewhere.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexdtt.elsewhere.R
import io.github.alexdtt.elsewhere.model.AppEntry
import kotlinx.coroutines.delay

private const val WAIT_SECONDS = 10

/** A pause before a distracting app. Leaving this screen starts the wait again next time. */
@Composable
fun WaitScreen(
    app: AppEntry,
    opensToday: Int,
    idea: String?,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    clock: () -> Long = SystemClock::elapsedRealtime,
) {
    val left = countdown(app.id, clock)
    Column(
        Modifier.fillMaxSize().announced(R.string.wait_title).safeDrawingPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.wait_title), Modifier.padding(bottom = 40.dp).semantics { heading() },
            fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
        Pause(app, opensToday, idea, left)
        Button(
            onCancel, Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.Black),
        ) { Text(stringResource(R.string.never_mind), fontSize = 16.sp) }
        Spacer(Modifier.height(8.dp))
        TextButton(onOpen, Modifier.fillMaxWidth().height(52.dp), enabled = left == 0) {
            Text(stringResource(R.string.open), fontSize = 16.sp)
        }
    }
}

/** What the wait shows above its buttons. */
@Composable
fun ColumnScope.Pause(app: AppEntry, opensToday: Int, idea: String?, left: Int) {
    AppIcon(app, 60.dp)
    Text(app.label, Modifier.padding(top = 12.dp).spokenAs(app), fontSize = 18.sp)
    if (opensToday > 0) Text(
        pluralStringResource(R.plurals.opened_today, opensToday, opensToday),
        Modifier.padding(top = 4.dp), color = QuietInk, fontSize = 14.sp, lineHeight = 20.sp,
    )
    CountdownText(left, stringResource(R.string.wait_question), Modifier.height(140.dp).padding(top = 40.dp))
    if (idea != null) Text(
        idea, Modifier.padding(bottom = 32.dp), color = QuietInk, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center,
    )
}

/** The seconds left, each fading into the next, and then [after]. */
@Composable
fun CountdownText(left: Int, after: String, modifier: Modifier) = AnimatedContent(
    left, modifier.fillMaxWidth(),
    transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) using null },
    contentAlignment = Alignment.TopCenter, label = "countdown",
) { seconds ->
    Text(
        if (seconds > 0) "$seconds" else after,
        // A screen reader says when the wait is over, not every second.
        if (seconds > 0) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        fontSize = if (seconds > 0) 64.sp else 22.sp, lineHeight = if (seconds > 0) 72.sp else 30.sp,
        fontWeight = FontWeight.Light, textAlign = TextAlign.Center,
    )
}

/** Seconds left of the wait. It starts again for another [key], or when the screen was left. */
@Composable
fun countdown(key: Any, clock: () -> Long): Int {
    var left by remember(key) { mutableIntStateOf(WAIT_SECONDS) }
    LaunchedEffect(key) {
        val end = clock() + WAIT_SECONDS * 1000L
        while (left > 0) {
            delay(100)
            left = ((end - clock() + 999) / 1000).toInt().coerceAtLeast(0)
        }
    }
    return left
}
