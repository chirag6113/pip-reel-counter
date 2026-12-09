package com.pip.app.health

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pip.app.MainActivity
import com.pip.app.R
import com.pip.app.counting.ReelCounterService
import com.pip.app.counting.ReelStore

/**
 * "Is Pip still counting?" Android (especially Vivo/Xiaomi/Oppo) silently turns accessibility
 * services off after app updates, reboots or battery clean-ups. We check periodically and after
 * those events, and nudge the user with one gentle notification.
 */
object Health {
    private const val CHANNEL = "pip_health"
    private const val NOTIF_ID = 7302
    private const val JOB_PERIODIC = 4401
    private const val JOB_SOON = 4402

    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (js.getPendingJob(JOB_PERIODIC) == null) {
            js.schedule(
                JobInfo.Builder(JOB_PERIODIC, ComponentName(ctx, HealthJob::class.java))
                    .setPeriodic(15 * 60 * 1000L).setPersisted(true).build()
            )
        }
    }

    /** One check a few seconds from now (after an update the switch flips off a moment later). */
    fun checkSoon(ctx: Context, delayMs: Long = 8000) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        js.schedule(JobInfo.Builder(JOB_SOON, ComponentName(ctx, HealthJob::class.java)).setMinimumLatency(delayMs).setOverrideDeadline(delayMs + 20000).build())
    }

    fun check(ctx: Context) {
        ReelStore.init(ctx)
        if (ReelStore.everEnabled && !ReelCounterService.isEnabled(ctx)) notifyStopped(ctx)
    }

    fun onCounterOn(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID)
        schedule(ctx)
    }

    fun notificationsAllowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun batteryUnrestricted(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true

    private fun notifyStopped(ctx: Context) {
        if (!notificationsAllowed(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pip health", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Tells you when your phone stops Pip from counting"
        })
        val open = PendingIntent.getActivity(
            ctx, 1, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "fix")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        nm.notify(
            NOTIF_ID, NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_pip_notif)
                .setColor(0xFFFFB45E.toInt())
                .setContentTitle("Pip stopped counting 😵")
                .setContentText("Your phone switched Pip off. Tap to turn it back on — takes 30 seconds.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("Your phone switched Pip off (this happens after updates or battery clean-ups). Tap to turn it back on — takes 30 seconds."))
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
                .build()
        )
    }
}

class HealthJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean { Health.check(this); return false }
    override fun onStopJob(params: JobParameters?): Boolean = false
}

class HealthReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Health.schedule(ctx)
        Health.checkSoon(ctx)
    }
}
