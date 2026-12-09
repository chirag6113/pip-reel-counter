package com.pip.app.home

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pip.app.counting.ReelStore
import com.pip.app.feel.LocalFeel
import com.pip.app.health.NotifState
import com.pip.app.health.Notifs
import com.pip.app.health.findActivity
import com.pip.app.health.notifState
import com.pip.app.onboarding.GhostButton
import com.pip.app.onboarding.PrimaryButton
import com.pip.app.pip.Mood
import com.pip.app.pip.Pip
import com.pip.app.ui.Pc
import com.pip.app.ui.Type
import kotlinx.coroutines.delay

class NotifRequester(val state: NotifState, val request: () -> Unit, val refresh: () -> Unit)

/**
 * One place that knows how to ask for notifications the Android way:
 *  Granted → nothing to do · 1st ask → system prompt · after one "Don't allow" → system prompt once more ·
 *  after the second "Don't allow" (or "don't ask again") → open Pip's notification settings.
 * Only ever triggered by a tap — never automatically.
 */
@Composable
fun rememberNotifRequester(onResult: (granted: Boolean) -> Unit = {}): NotifRequester {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(notifState(ctx)) }
    var launchedAt by remember { mutableLongStateOf(0L) }
    // pick up changes made in Settings while we were away
    LaunchedEffect(Unit) { while (true) { delay(1000); state = notifState(ctx) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            val rationale = ctx.findActivity()?.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS) == true
            val instant = SystemClock.uptimeMillis() - launchedAt < 400 // Android answered without showing a prompt
            val before = ReelStore.notifDenials
            // Count denials ourselves: some Android versions keep re-showing the prompt forever,
            // others block it after two — either way, the 2nd "Don't allow" sends the user to Settings.
            ReelStore.notifDenials = when {
                instant -> 2                      // already blocked by Android → Settings from now on
                before == 0 && rationale -> 1     // first "Don't allow"
                before == 0 -> 0                  // prompt dismissed without choosing
                else -> 2                         // second "Don't allow"
            }
        }
        state = notifState(ctx)
        onResult(granted)
    }
    return NotifRequester(
        state,
        request = {
            when (val s = notifState(ctx)) {
                NotifState.Granted -> { state = s; onResult(true) }
                NotifState.FirstAsk, NotifState.SecondAsk -> { launchedAt = SystemClock.uptimeMillis(); launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                NotifState.OpenSettings -> ctx.startActivity(Notifs.appNotificationSettings(ctx))
            }
        },
        refresh = { state = notifState(ctx) },
    )
}

/** The friendly in-app ask, shown once right after counting is switched on. */
@Composable
fun NotifAsk(onDone: () -> Unit) {
    val feel = LocalFeel.current
    var finished by remember { mutableStateOf(false) }
    val notif = rememberNotifRequester { granted ->
        if (finished) return@rememberNotifRequester
        finished = true
        if (granted) feel.success()
        onDone()
    }
    LaunchedEffect(Unit) { ReelStore.notifPromptSeen = true }
    // already allowed (e.g. via Settings) → move on
    LaunchedEffect(notif.state) { if (notif.state == NotifState.Granted && !finished) { finished = true; feel.success(); delay(500); onDone() } }

    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(500); feel.play(com.pip.app.feel.Feel.Snd.PICK, 0.6f); drop.animateTo(1f, spring(0.55f, 220f)) }
    val pipSize = (LocalConfiguration.current.screenHeightDp * 0.2f).coerceIn(100f, 170f).dp

    Column(Modifier.fillMaxSize().background(Pc.Bg).systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(0.6f))
        // preview of what a Pip notification looks like, dropping in from the top
        Row(
            Modifier.graphicsLayer { alpha = drop.value; translationY = (1 - drop.value) * -80f }
                .fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Pc.Raised).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Pc.AmberTint), contentAlignment = Alignment.Center) { Pip(Modifier.size(34.dp), face = true, idle = false) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Pip · now", style = Type.caption, color = Pc.Muted)
                Text("You're at 32/40 reels 🫣", style = Type.label, color = Pc.Text)
                Text("8 left for today. Maybe stop here?", style = Type.caption, color = Pc.Text2)
            }
        }
        Spacer(Modifier.height(22.dp))
        Pip(Modifier.size(pipSize), mood = Mood.Happy)
        Spacer(Modifier.height(10.dp))
        Text("Can Pip ping you?", style = Type.h1, color = Pc.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text("Just a few gentle nudges. Never spam.", style = Type.body, color = Pc.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Pc.Card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((e, t) in listOf(
                "🫣" to "A heads-up when you reach 80% of your limit",
                "🌙" to "Your daily wrap at 9:30 PM",
                "🛠️" to "An alert if your phone switches Pip off",
            )) Row(verticalAlignment = Alignment.CenterVertically) { Text(e, style = Type.h2); Spacer(Modifier.width(12.dp)); Text(t, style = Type.body, color = Pc.Text) }
        }
        Spacer(Modifier.weight(1f))
        if (notif.state == NotifState.OpenSettings) Text("Notifications are blocked for Pip. Turn them on in Settings → Notifications.", style = Type.caption, color = Pc.Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 10.dp))
        PrimaryButton(if (notif.state == NotifState.OpenSettings) "Open settings" else "Allow notifications") { notif.request() }
        GhostButton("Not now") { if (!finished) { finished = true; onDone() } }
    }
}
