package com.pip.app.health

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.pip.app.MainActivity
import com.pip.app.R
import com.pip.app.counting.ReelStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Pip's notifications — few, useful, never spammy (modelled on what the reference apps send):
 *  • pip_health  (high)    "Pip stopped counting" — see [Health]
 *  • pip_nudges  (default) heads-up when you reach 80% of today's limit (once a day)
 *  • pip_daily   (low)     daily wrap at 9:30 PM: how today went vs your limit
 */
object Notifs {
    const val CH_HEALTH = "pip_health"
    const val CH_NUDGES = "pip_nudges"
    const val CH_DAILY = "pip_daily"
    private const val ID_NUDGE = 7310
    private const val ID_WRAP = 7311

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_HEALTH, "Pip health", NotificationManager.IMPORTANCE_HIGH).apply { description = "When your phone stops Pip from counting" },
            NotificationChannel(CH_NUDGES, "Limit heads-ups", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "When you're close to today's reel limit" },
            NotificationChannel(CH_DAILY, "Daily wrap", NotificationManager.IMPORTANCE_LOW).apply { description = "Your reels summary every evening" },
        ))
    }

    fun openAppIntent(ctx: Context, reqCode: Int, open: String? = null): PendingIntent = PendingIntent.getActivity(
        ctx, reqCode,
        Intent(ctx, MainActivity::class.java).apply { open?.let { putExtra(MainActivity.EXTRA_OPEN, it) } }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun post(ctx: Context, id: Int, channel: String, title: String, text: String, open: String? = null) {
        if (!Health.notificationsAllowed(ctx)) return
        ensureChannels(ctx)
        ctx.getSystemService(NotificationManager::class.java)?.notify(id, NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_pip_notif).setColor(0xFFFFB45E.toInt())
            .setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(ctx, id, open)).setAutoCancel(true).setOnlyAlertOnce(true).build())
    }

    /** Called by the counter after each reel: one heads-up per day at 80% of the limit. */
    fun maybePaceNudge(ctx: Context, total: Int, limit: Int) {
        if (!ReelStore.nudgesOn || limit <= 0) return
        val at = (limit * 0.8f).toInt().coerceAtLeast(1)
        val today = LocalDate.now().toString()
        if (total < at || total >= limit || ReelStore.lastNudgeDate == today) return
        ReelStore.lastNudgeDate = today
        postNudge(ctx, total, limit)
    }

    fun postNudge(ctx: Context, total: Int, limit: Int) =
        post(ctx, ID_NUDGE, CH_NUDGES, "You're at $total/$limit reels 🫣", "${limit - total} left for today. Pip is getting dizzy — maybe stop here?")

    fun postDailyWrap(ctx: Context) {
        ReelStore.init(ctx)
        if (!ReelStore.wrapOn) return
        val t = ReelStore.today.value.total
        val limit = ReelStore.effectiveLimit
        val mins = t * 30 / 60
        val (title, text) = when {
            t == 0 -> "Zero reels today 🌱" to "Not a single one. Pip is proud of you."
            t <= limit -> "Today: $t reels · ${mins} min ✅" to "${limit - t} under your limit of $limit. Same again tomorrow?"
            else -> "Today: $t reels · ${mins} min" to "${t - limit} over your limit. Tomorrow is a fresh start — Pip believes in you."
        }
        post(ctx, ID_WRAP, CH_DAILY, title, text)
    }

    /** Inexact daily alarm at 21:30 (no exact-alarm permission needed). */
    fun scheduleDailyWrap(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        var next = LocalDateTime.now().withHour(21).withMinute(30).withSecond(0)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(ctx, 21, Intent(ctx, DailyWrapReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun appNotificationSettings(ctx: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

class DailyWrapReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Notifs.postDailyWrap(ctx)
        Notifs.scheduleDailyWrap(ctx)
    }
}

/**
 * Where a notification-permission ask stands, following Android's rules:
 *  Granted        → never ask again.
 *  FirstAsk       → never asked: show the system prompt.
 *  SecondAsk      → denied once: Android allows the prompt one more time.
 *  OpenSettings   → denied twice (or "don't ask again"): only Settings can turn it on.
 */
enum class NotifState { Granted, FirstAsk, SecondAsk, OpenSettings }

fun Context.findActivity(): Activity? { var c: Context? = this; while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }; return null }

fun notifState(ctx: Context): NotifState {
    if (Health.notificationsAllowed(ctx)) return NotifState.Granted
    if (Build.VERSION.SDK_INT < 33) return NotifState.OpenSettings          // pre-13: blocked only via settings
    return when (ReelStore.notifDenials) {
        0 -> NotifState.FirstAsk
        1 -> NotifState.SecondAsk
        else -> NotifState.OpenSettings
    }
}
