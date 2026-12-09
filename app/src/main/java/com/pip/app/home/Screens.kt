package com.pip.app.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pip.app.counting.ReelApps
import com.pip.app.counting.ReelCounterService
import com.pip.app.counting.ReelStore
import com.pip.app.feel.LocalFeel
import com.pip.app.onboarding.GhostButton
import com.pip.app.onboarding.PrimaryButton
import com.pip.app.onboarding.Squish
import com.pip.app.onboarding.styled
import com.pip.app.pip.Mood
import com.pip.app.pip.Pip
import com.pip.app.ui.Pc
import com.pip.app.ui.Type
import kotlinx.coroutines.delay
import java.time.format.TextStyle
import java.util.Locale

fun openAccessibilitySettings(ctx: Context) {
    val me = ComponentName(ctx, ReelCounterService::class.java)
    val details = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
        .putExtra(Intent.EXTRA_COMPONENT_NAME, me.flattenToString())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { ctx.startActivity(details) } catch (_: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Google Play "prominent disclosure" + enable flow. */
@Composable
fun EnableCounting(onEnabled: () -> Unit, onSkip: () -> Unit) {
    val ctx = LocalContext.current
    val feel = LocalFeel.current
    var agreed by remember { mutableStateOf(ReelStore.disclosureAccepted) }
    LaunchedEffect(Unit) { while (true) { if (ReelCounterService.isEnabled(ctx)) { feel.success(); onEnabled(); break }; delay(800) } }
    Column(Modifier.fillMaxSize().background(Pc.Bg).systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Pip(Modifier.size((LocalConfiguration.current.screenHeightDp * 0.15f).coerceIn(80f, 130f).dp))
        Spacer(Modifier.height(8.dp))
        Text("How Pip counts your reels", style = Type.h1, color = Pc.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Pip uses Android Accessibility to notice when a Reel or Short is on screen.", style = Type.body, color = Pc.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Pc.Card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            for ((e, t) in listOf(
                "👀" to "Only looks at Instagram, YouTube, TikTok, Facebook, Snapchat, Moj & Josh",
                "🔒" to "Never reads your messages, passwords or anything you type",
                "📱" to "Only the counts are saved — on your phone",
                "⚙️" to "Turn it off anytime in Settings",
            )) Row(verticalAlignment = Alignment.CenterVertically) { Text(e, style = Type.h2); Spacer(Modifier.width(12.dp)); Text(t, style = Type.body, color = Pc.Text) }
        }
        Spacer(Modifier.height(16.dp))
        Squish(true, { agreed = !agreed }) { m ->
            Row(m.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (agreed) Pc.Amber else Color.Transparent).border(2.dp, if (agreed) Pc.Amber else Pc.StrokeStrong, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                    if (agreed) Text("✓", style = Type.label, color = Pc.OnAccent)
                }
                Spacer(Modifier.width(12.dp)); Text("I understand and agree", style = Type.body, color = Pc.Text)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Next screen: tap “Pip — reel counter”, switch it on, then press back.", style = Type.caption, color = Pc.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Agree & turn on", enabled = agreed) { ReelStore.disclosureAccepted = true; openAccessibilitySettings(ctx) }
        GhostButton("Not now", onClick = onSkip)
    }
}

@Composable
fun Home(onFixPermission: () -> Unit) {
    val ctx = LocalContext.current
    val feel = LocalFeel.current
    val today by ReelStore.today.collectAsState()
    val last by ReelStore.last.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var enabled by remember { mutableStateOf(ReelCounterService.isEnabled(ctx)) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); enabled = ReelCounterService.isEnabled(ctx); ReelStore.refresh(); delay(1000) } }
    val limit = ReelStore.effectiveLimit
    val ratio = today.total / limit.toFloat()
    val prog by animateFloatAsState(ratio.coerceAtMost(1f), spring(0.7f, 90f), label = "p")
    val bump = remember { Animatable(1f) }
    LaunchedEffect(today.total) { if (today.total > 0) { feel.tick(0.4f); bump.snapTo(1.15f); bump.animateTo(1f, spring(0.4f, 400f)) } }
    var bubbleOn by remember { mutableStateOf(ReelStore.bubbleOn) }
    // Never auto-prompt here: notifications are asked only when the user taps (in-app ask / card below).
    val notif = rememberNotifRequester()
    LaunchedEffect(enabled) {
        if (!enabled && ReelStore.everEnabled) { onFixPermission(); return@LaunchedEffect }
        if (enabled) com.pip.app.health.Health.onCounterOn(ctx)
    }

    Column(Modifier.fillMaxSize().background(Pc.Bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("Pip is watching your reels", style = Type.caption, color = Pc.Muted); Text("Today", style = Type.h1, color = Pc.Text) }
            Text(if (enabled) "● Counting" else "● Off", style = Type.caption, color = if (enabled) Pc.Mint else Pc.Coral,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) Color(0xFF14301F) else Pc.CoralTint).padding(horizontal = 12.dp, vertical = 6.dp))
        }
        // Gentle card when notifications are off (snoozable for a day); handles 2nd ask + Settings.
        val snoozed = ReelStore.notifCardSnoozedUntil >= java.time.LocalDate.now().toString()
        if (enabled && notif.state != com.pip.app.health.NotifState.Granted && ReelStore.notifPromptSeen && !snoozed) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Pc.AmberTint).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🔔", style = Type.h2); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Notifications are off", style = Type.label, color = Pc.Text)
                    Text("Pip can't warn you if counting stops, or send your daily wrap.", style = Type.caption, color = Pc.Text2)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Squish(true, { notif.request() }) { m ->
                            Text(if (notif.state == com.pip.app.health.NotifState.OpenSettings) "Open settings" else "Turn on", style = Type.label, color = Pc.OnAccent,
                                modifier = m.clip(RoundedCornerShape(14.dp)).background(Pc.Amber).padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Squish(true, { ReelStore.notifCardSnoozedUntil = java.time.LocalDate.now().toString(); notif.refresh() }) { m ->
                            Text("Not today", style = Type.caption, color = Pc.Text2, modifier = m.padding(6.dp))
                        }
                    }
                }
            }
        }
        if (!enabled) {
            Squish(true, onFixPermission) { m ->
                Row(m.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Pc.CoralTint).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("😵", style = Type.h2); Spacer(Modifier.width(10.dp))
                    Text(styled("{Pip isn't counting.} Tap to turn on Accessibility."), style = Type.body, color = Pc.Text)
                }
            }
        }
        // hero ring
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Pc.Card).padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ringSize = (LocalConfiguration.current.screenWidthDp * 0.52f).coerceIn(160f, 230f).dp
            Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 12.dp.toPx(); val inset = sw / 2 + 4.dp.toPx()
                    drawArc(Pc.Stroke, -90f, 360f, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = Stroke(sw))
                    drawArc(if (ratio >= 1f) Brush.sweepGradient(listOf(Pc.Coral, Color(0xFFFF8A65), Pc.Coral)) else Brush.sweepGradient(listOf(Pc.AmberLight, Pc.Amber, Pc.AmberDeep, Pc.AmberLight)),
                        -90f, 360f * prog, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = Stroke(sw, cap = StrokeCap.Round))
                }
                Pip(Modifier.size(ringSize * 0.62f), mood = when { ratio >= 1f -> Mood.Dizzy; ratio < 0.5f -> Mood.Happy; else -> Mood.Happy }, rot = (ratio - 0.4f).coerceIn(0f, 1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${today.total}", style = Type.display, color = if (ratio >= 1f) Pc.Coral else Pc.Text, modifier = Modifier.scale(bump.value))
                Text("  / $limit reels", style = Type.bodyL, color = Pc.Muted, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(
                when {
                    ratio >= 1f -> "🔒 Reels locked till midnight · blocked ${ReelStore.blocksToday}×"
                    ReelStore.bonusToday > 0 -> "${(limit - today.total).coerceAtLeast(0)} left · incl. ${ReelStore.bonusToday} extra"
                    else -> "${(limit - today.total).coerceAtLeast(0)} left · resets at midnight"
                },
                style = Type.body, color = Pc.Text2
            )
        }
        // stat tiles
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val mins = today.total * 30 / 60
            Tile("Time on reels", if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m", Modifier.weight(1f))
            Tile("Last reel", last?.let { ago(now - it.at) } ?: "—", Modifier.weight(1f))
        }
        Text("By app", style = Type.h2, color = Pc.Text)
        val apps = today.byApp.entries.groupBy({ ReelApps.labels[it.key] ?: it.key }, { it.value }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }
        if (apps.isEmpty()) Text("Nothing yet. Open YouTube Shorts or Instagram Reels and scroll — Pip will count here live.", style = Type.body, color = Pc.Muted)
        for ((label, n) in apps) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Pc.Card).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(appColor(label))); Spacer(Modifier.width(12.dp))
                Text(label, style = Type.label, color = Pc.Text, modifier = Modifier.weight(1f))
                Text("$n", style = Type.h2, color = Pc.Text)
            }
        }
        Text("Last 7 days", style = Type.h2, color = Pc.Text)
        val week = remember(today.total) { ReelStore.last7() }
        val max = (week.maxOf { it.second }.coerceAtLeast(limit)).toFloat()
        Row(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(Pc.Card).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            for ((d, v) in week) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                    Box(Modifier.width(26.dp).height((90 * (v / max)).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(8.dp)).background(if (v > limit) Pc.Coral else if (d == week.last().first) Pc.Amber else Pc.StrokeStrong))
                    Spacer(Modifier.height(6.dp))
                    Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = Type.caption, color = Pc.Muted)
                }
            }
        }
        Text("Settings", style = Type.h2, color = Pc.Text)
        SettingToggle("Floating counter", "Shows Pip + your count over Reels & Shorts", bubbleOn) { bubbleOn = it; ReelStore.bubbleOn = it }
        var wrapOn by remember { mutableStateOf(ReelStore.wrapOn) }
        var nudgesOn by remember { mutableStateOf(ReelStore.nudgesOn) }
        SettingToggle("Daily wrap · 9:30 PM", "How today went vs your limit", wrapOn) { wrapOn = it; ReelStore.wrapOn = it }
        SettingToggle("Limit heads-up", "A nudge when you reach 80% of today's limit", nudgesOn) { nudgesOn = it; ReelStore.nudgesOn = it }
        last?.let { Text("debug · last detection: ${ReelApps.labels[it.pkg]} via ${it.how}", style = Type.caption, color = Pc.Muted) }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun SettingToggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val feel = LocalFeel.current
    val k by animateFloatAsState(if (on) 1f else 0f, spring(0.6f, 500f), label = "tg")
    Squish(true, { feel.click(0.5f); onChange(!on) }, sound = true) { m ->
        Row(m.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Pc.Card).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, style = Type.label, color = Pc.Text); Text(sub, style = Type.caption, color = Pc.Muted) }
            Box(Modifier.size(52.dp, 32.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Pc.Amber else Pc.CardHover)) {
                Box(Modifier.padding(start = (4 + 20 * k).dp, top = 4.dp).size(24.dp).clip(CircleShape).background(if (on) Pc.OnAccent else Pc.Muted))
            }
        }
    }
}

/** "Pip stopped counting" — shown from the health notification or when the switch is found off. */
@Composable
fun FixCounting(onFixed: () -> Unit, onLater: () -> Unit) {
    val ctx = LocalContext.current
    val feel = LocalFeel.current
    var acc by remember { mutableStateOf(ReelCounterService.isEnabled(ctx)) }
    var notif by remember { mutableStateOf(com.pip.app.health.Health.notificationsAllowed(ctx)) }
    var battery by remember { mutableStateOf(com.pip.app.health.Health.batteryUnrestricted(ctx)) }
    LaunchedEffect(Unit) {
        feel.reveal()
        while (true) {
            acc = ReelCounterService.isEnabled(ctx); notif = com.pip.app.health.Health.notificationsAllowed(ctx); battery = com.pip.app.health.Health.batteryUnrestricted(ctx)
            if (acc) { feel.success(); delay(700); onFixed(); break }
            delay(800)
        }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1416), Pc.Bg))).systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Pip(Modifier.size((LocalConfiguration.current.screenHeightDp * 0.2f).coerceIn(100f, 180f).dp), mood = if (acc) Mood.Proud else Mood.Dizzy, rot = if (acc) 0f else 0.6f)
        Spacer(Modifier.height(12.dp))
        Text(if (acc) "Pip is back! 🎉" else "Pip stopped counting 😵", style = Type.h1, color = Pc.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Your phone switched Pip off — this happens after updates and battery clean-ups, especially on Vivo, Xiaomi and Oppo.", style = Type.body, color = Pc.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Pc.Card).padding(6.dp)) {
            StatusRow("Accessibility (counting)", acc) { openAccessibilitySettings(ctx) }
            StatusRow("Notifications (so Pip can warn you)", notif) {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            StatusRow("Battery: don't restrict Pip", battery) {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Tap “Pip — reel counter”, switch it on, then press back.", style = Type.caption, color = Pc.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Fix in 30 seconds") { openAccessibilitySettings(ctx) }
        GhostButton("Later", onClick = onLater)
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, onFix: () -> Unit) {
    Squish(!ok, onFix) { m ->
        Row(m.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = Type.body, color = Pc.Text, modifier = Modifier.weight(1f))
            Text(if (ok) "✓ OK" else "Fix ›", style = Type.label, color = if (ok) Pc.Mint else Pc.Coral)
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Pc.Card).padding(16.dp)) {
        Text(label, style = Type.caption, color = Pc.Text2); Spacer(Modifier.height(4.dp)); Text(value, style = Type.h2, color = Pc.Text)
    }
}

private fun ago(ms: Long): String = when { ms < 60_000 -> "${ms / 1000}s ago"; ms < 3_600_000 -> "${ms / 60_000}m ago"; else -> "${ms / 3_600_000}h ago" }
private fun appColor(label: String) = when {
    label.startsWith("Instagram") -> Color(0xFFE1306C); label.startsWith("YouTube") -> Color(0xFFFF2D2D)
    label.startsWith("TikTok") -> Color(0xFF25F4EE); label.startsWith("Facebook") -> Color(0xFF1877F2)
    label.startsWith("Snapchat") -> Color(0xFFFFFC00); else -> Pc.Lilac
}
