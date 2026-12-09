package com.pip.app.counting

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime

data class Today(val date: String, val byApp: Map<String, Int>) { val total: Int get() = byApp.values.sum() }
data class LastReel(val pkg: String, val at: Long, val how: String)

/**
 * Local-only reel counts. Keys:  d:<yyyy-MM-dd>:<pkg>  and  h:<yyyy-MM-dd>:<HH>.
 * The service and UI share one process, so a StateFlow keeps the UI live.
 */
object ReelStore {
    private lateinit var prefs: SharedPreferences
    private val _today = MutableStateFlow(Today(LocalDate.now().toString(), emptyMap()))
    val today: StateFlow<Today> = _today
    private val _last = MutableStateFlow<LastReel?>(null)
    val last: StateFlow<LastReel?> = _last

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.applicationContext.getSharedPreferences("pip_counts", Context.MODE_PRIVATE)
        refresh()
    }

    private fun date() = LocalDate.now().toString()

    fun refresh() {
        val d = date()
        val m = ReelApps.labels.keys.associateWith { prefs.getInt("d:$d:$it", 0) }.filterValues { it > 0 }
        _today.value = Today(d, m)
        val at = prefs.getLong("last_at", 0L)
        if (at > 0 && (_last.value?.at ?: 0L) < at) _last.value = LastReel(prefs.getString("last_pkg", "") ?: "", at, prefs.getString("last_how", "") ?: "")
    }

    @Synchronized
    fun add(pkg: String, how: String) {
        val d = date()
        val hour = "%02d".format(LocalTime.now().hour)
        prefs.edit()
            .putInt("d:$d:$pkg", prefs.getInt("d:$d:$pkg", 0) + 1)
            .putInt("h:$d:$hour", prefs.getInt("h:$d:$hour", 0) + 1)
            .putLong("last_at", System.currentTimeMillis()).putString("last_pkg", pkg).putString("last_how", how)
            .apply()
        _last.value = LastReel(pkg, System.currentTimeMillis(), how)
        refresh()
    }

    fun dayTotal(d: LocalDate): Int = ReelApps.labels.keys.sumOf { prefs.getInt("d:$d:$it", 0) }
    fun last7(): List<Pair<LocalDate, Int>> = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }.map { it to dayTotal(it) }
    fun hours(): List<Int> { val d = date(); return (0..23).map { prefs.getInt("h:$d:${"%02d".format(it)}", 0) } }

    // ---- daily lock --------------------------------------------------------------------
    /** Extra reels granted today via "5 more" (resets each day). */
    val bonusToday: Int get() = prefs.getInt("bonus:${date()}", 0)
    /** How many times "5 more" was used today — drives the escalating wait. */
    val extensionsToday: Int get() = prefs.getInt("ext:${date()}", 0)
    val effectiveLimit: Int get() = limit + bonusToday
    fun isLocked(): Boolean = _today.value.total >= effectiveLimit
    /** Seconds to wait before the next "5 more" is allowed: 15, 30, 60, 120… */
    fun nextWaitSeconds(): Int = 15 shl extensionsToday.coerceAtMost(4)
    fun grantMore(n: Int = 5) {
        val d = date()
        prefs.edit().putInt("bonus:$d", bonusToday + n).putInt("ext:$d", extensionsToday + 1).apply()
        refresh()
    }
    val blocksToday: Int get() = prefs.getInt("blocks:${date()}", 0)
    fun noteBlock() { prefs.edit().putInt("blocks:${date()}", blocksToday + 1).apply() }

    // ---- bubble & health ---------------------------------------------------------------
    var bubbleOn: Boolean
        get() = prefs.getBoolean("bubble_on", true)
        set(v) = prefs.edit().putBoolean("bubble_on", v).apply()
    var bubbleX: Int
        get() = prefs.getInt("bubble_x", -1)
        set(v) = prefs.edit().putInt("bubble_x", v).apply()
    var bubbleY: Int
        get() = prefs.getInt("bubble_y", -1)
        set(v) = prefs.edit().putInt("bubble_y", v).apply()
    /** 0 = never denied, 1 = "Don't allow" once (Android lets us ask once more), 2 = blocked → Settings only. */
    var notifDenials: Int
        get() = prefs.getInt("notif_denials", 0)
        set(v) = prefs.edit().putInt("notif_denials", v).apply()
    /** The friendly in-app ask was shown (after counting is switched on). */
    var notifPromptSeen: Boolean
        get() = prefs.getBoolean("notif_prompt_seen", false)
        set(v) = prefs.edit().putBoolean("notif_prompt_seen", v).apply()
    /** Home card "turn on notifications" hidden until this date (yyyy-MM-dd). */
    var notifCardSnoozedUntil: String
        get() = prefs.getString("notif_card_snooze", "") ?: ""
        set(v) = prefs.edit().putString("notif_card_snooze", v).apply()
    var nudgesOn: Boolean
        get() = prefs.getBoolean("nudges_on", true)
        set(v) = prefs.edit().putBoolean("nudges_on", v).apply()
    var wrapOn: Boolean
        get() = prefs.getBoolean("wrap_on", true)
        set(v) = prefs.edit().putBoolean("wrap_on", v).apply()
    var lastNudgeDate: String
        get() = prefs.getString("last_nudge", "") ?: ""
        set(v) = prefs.edit().putString("last_nudge", v).apply()
    /** True once the counter has ever been switched on — so "off" later means Android turned it off. */
    var everEnabled: Boolean
        get() = prefs.getBoolean("ever_enabled", false)
        set(v) = prefs.edit().putBoolean("ever_enabled", v).apply()

    var limit: Int
        get() = prefs.getInt("limit", 40)
        set(v) = prefs.edit().putInt("limit", v).apply()
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = prefs.edit().putBoolean("onboarded", v).apply()
    var disclosureAccepted: Boolean
        get() = prefs.getBoolean("disclosure", false)
        set(v) = prefs.edit().putBoolean("disclosure", v).apply()
}
