package com.pip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pip.app.counting.ReelCounterService
import com.pip.app.counting.ReelStore
import com.pip.app.feel.Feel
import com.pip.app.feel.LocalFeel
import com.pip.app.home.EnableCounting
import com.pip.app.home.FixCounting
import com.pip.app.home.NotifAsk
import com.pip.app.health.Health
import com.pip.app.home.Home
import com.pip.app.onboarding.Onboarding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private lateinit var feel: Feel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReelStore.init(this)
        Health.schedule(this)
        feel = Feel(this)
        val open = intent.getStringExtra(EXTRA_OPEN)
        val openFix = open == "fix"
        // Debug shortcuts (adb: --es open onboarding|home|fix|lock --ei beat N --ei stage N) for layout checks
        val dbgBeat = if (BuildConfig.DEBUG) intent.getIntExtra("beat", -1) else -1
        val dbgStage = if (BuildConfig.DEBUG) intent.getIntExtra("stage", 0) else 0
        if (BuildConfig.DEBUG && open == "testnotifs") { com.pip.app.health.Notifs.postNudge(this, 32, 40); com.pip.app.health.Notifs.postDailyWrap(this) }
        if (BuildConfig.DEBUG && open == "lock") { startActivity(android.content.Intent(this, com.pip.app.counting.BlockActivity::class.java).putExtra("pkg", "com.google.android.youtube")); }
        setContent {
            CompositionLocalProvider(LocalFeel provides feel) {
                val ctx = LocalContext.current
                var screen by remember {
                    val on = ReelCounterService.isEnabled(ctx)
                    mutableStateOf(
                        when {
                            dbgBeat >= 0 -> "onboarding"
                            BuildConfig.DEBUG && open == "home" -> "home"
                            BuildConfig.DEBUG && openFix -> "fix"
                            BuildConfig.DEBUG && open == "notify" -> "notify"
                            !ReelStore.onboarded -> "onboarding"
                            !on && (openFix || ReelStore.everEnabled) -> "fix"
                            !on && !ReelStore.disclosureAccepted -> "enable"
                            on && needsNotifAsk(ctx) -> "notify"
                            else -> "home"
                        }
                    )
                }
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(com.pip.app.ui.Pc.Bg), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                AnimatedContent(screen, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) }, label = "root") { s ->
                    when (s) {
                        "onboarding" -> Onboarding(startBeat = dbgBeat.coerceAtLeast(0), startStage = dbgStage, onFinish = { limit -> ReelStore.limit = limit; ReelStore.onboarded = true; screen = if (!ReelCounterService.isEnabled(ctx)) "enable" else if (needsNotifAsk(ctx)) "notify" else "home" })
                        "enable" -> Capped { EnableCounting(onEnabled = { screen = if (needsNotifAsk(ctx)) "notify" else "home" }, onSkip = { screen = "home" }) }
                        "notify" -> Capped { NotifAsk(onDone = { screen = "home" }) }
                        "fix" -> Capped { FixCounting(onFixed = { screen = "home" }, onLater = { screen = "home" }) }
                        else -> Capped { Home(onFixPermission = { screen = if (ReelStore.everEnabled) "fix" else "enable" }) }
                    }
                }
                }
            }
        }
    }

    override fun onDestroy() { feel.release(); super.onDestroy() }

    companion object { const val EXTRA_OPEN = "open" }
}

/** Show the friendly notification ask once, only if notifications aren't already on. */
private fun needsNotifAsk(ctx: android.content.Context) =
    !ReelStore.notifPromptSeen && com.pip.app.health.notifState(ctx) != com.pip.app.health.NotifState.Granted

/** Keeps non-onboarding screens at a readable width on tablets / foldables. */
@androidx.compose.runtime.Composable
private fun Capped(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.widthIn(max = 600.dp).fillMaxSize()) { content() }
    }
}
