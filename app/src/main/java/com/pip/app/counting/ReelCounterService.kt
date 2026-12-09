package com.pip.app.counting

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * Counts short videos. Only reacts to the reel apps listed in the service config, only reads
 * on-screen structure (ids, labels), never typed text, and stores nothing but counts.
 */
class ReelCounterService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var pendingPkg: String? = null
    private val lastSig = HashMap<String, String>()
    private var candidate: String? = null
    private var candidateSince = 0L
    private var lastCountAt = 0L

    private val scanRunnable = Runnable { scanNow() }
    private val bubble by lazy { BubbleController(this) }

    /** While the bubble is up, hide it as soon as the user is no longer in a reel app. */
    private val watchdog = object : Runnable {
        override fun run() {
            if (!bubble.showing) return
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString()
            // Picture-in-picture players and dialogs don't count: the reel app must fill the screen.
            val bounds = Rect().also { root?.getBoundsInScreen(it) }
            val fullScreen = bounds.height() > resources.displayMetrics.heightPixels * 0.7f
            if (pkg == null || pkg !in ReelApps.labels || !fullScreen) bubble.hide() else main.postDelayed(this, 1000)
        }
    }

    override fun onServiceConnected() {
        ReelStore.init(this)
        ReelStore.everEnabled = true
        com.pip.app.health.Health.onCounterOn(this)
        trace(this, "connected")
    }

    override fun onUnbind(intent: Intent?): Boolean { bubble.hide(); return super.onUnbind(intent) }

    private fun showBubble(pop: Boolean = false) {
        val wasShowing = bubble.showing
        bubble.show(ReelStore.today.value.total, ReelStore.effectiveLimit, pop)
        if (!wasShowing) { main.removeCallbacks(watchdog); main.postDelayed(watchdog, 1000) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (DEBUG && event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) trace(this, "event ${AccessibilityEvent.eventTypeToString(event.eventType)} $pkg")
        if (pkg !in ReelApps.labels) return
        pendingPkg = pkg
        // debounce bursts of content-changed events
        main.removeCallbacks(scanRunnable)
        main.postDelayed(scanRunnable, 180)
    }

    private fun scanNow() {
        val pkg = pendingPkg ?: return
        val root = rootInActiveWindow ?: run { trace(this, "no root"); return }
        if (root.packageName?.toString() != pkg) { trace(this, "root pkg ${root.packageName} != $pkg"); return }
        val screen = Rect().also { root.getBoundsInScreen(it) }
        val nodes = Detectors.flatten(root)
        val scan = Detectors.scan(pkg, nodes, screen)
        val sig = scan.signature
        if (DEBUG) trace(this, "scan $pkg nodes=${nodes.size} reel=${scan.isReel} how=${scan.how} sig=${sig?.take(70)}")
        val now = SystemClock.uptimeMillis()
        val fullScreen = screen.height() > resources.displayMetrics.heightPixels * 0.7f
        if (!scan.isReel || !fullScreen) { candidate = null; bubble.hide(); return }
        // Over the limit: any reel screen gets covered by the lock (and is not counted).
        if (ReelStore.isLocked()) { bubble.hide(); block(pkg); candidate = null; return }
        showBubble()
        if (sig == null) { candidate = null; return }
        if (sig == lastSig[pkg]) { candidate = null; return }
        if (candidate != sig) {
            // new short appeared: wait until it is stable (not mid-swipe) before counting
            candidate = sig; candidateSince = now
            main.removeCallbacks(scanRunnable)
            main.postDelayed(scanRunnable, STABLE_MS + 30)
            return
        }
        val waitStable = STABLE_MS - (now - candidateSince)
        val waitGap = MIN_GAP_MS - (now - lastCountAt)
        if (waitStable <= 0 && waitGap <= 0) {
            lastSig[pkg] = sig; candidate = null; lastCountAt = now
            ReelStore.add(pkg, scan.how)
            showBubble(pop = true)
            com.pip.app.health.Notifs.maybePaceNudge(this, ReelStore.today.value.total, ReelStore.effectiveLimit)
            trace(this, "+1 $pkg via ${scan.how} sig=${sig.take(80)}")
        } else {
            // same new short, not stable long enough yet: check again when it will be
            main.removeCallbacks(scanRunnable)
            main.postDelayed(scanRunnable, maxOf(waitStable, waitGap) + 30)
        }
    }

    private var lastBlockAt = 0L

    /** Cover the reel app with Pip's lock screen (rate-limited, never stacked). */
    private fun block(pkg: String) {
        val now = SystemClock.uptimeMillis()
        if (BlockActivity.visible || now - lastBlockAt < 1500) return
        lastBlockAt = now
        ReelStore.noteBlock()
        trace(this, "BLOCK $pkg total=${ReelStore.today.value.total} limit=${ReelStore.effectiveLimit}")
        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        )
    }

    override fun onInterrupt() {}

    companion object {
        const val TAG = "PipCounter"
        /** a new short must stay on screen this long (filters mid-swipe frames) */
        const val STABLE_MS = 400L
        /** never count two shorts closer than this */
        const val MIN_GAP_MS = 500L
        var DEBUG = false
        private var logFile: java.io.File? = null
        fun trace(ctx: Context, msg: String) {
            if (!DEBUG) return
            val f = logFile ?: java.io.File(ctx.filesDir, "pip_trace.log").also { logFile = it }
            if (f.length() > 400_000) f.delete()
            f.appendText("${System.currentTimeMillis() % 100000} $msg\n")
        }
        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, ReelCounterService::class.java).flattenToString()
            val on = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return on.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }
}
