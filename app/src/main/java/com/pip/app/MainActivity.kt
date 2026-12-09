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
import com.pip.app.health.Health
import com.pip.app.home.Home
import com.pip.app.onboarding.Onboarding

class MainActivity : ComponentActivity() {
    private lateinit var feel: Feel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReelStore.init(this)
        Health.schedule(this)
        feel = Feel(this)
        val openFix = intent.getStringExtra(EXTRA_OPEN) == "fix"
        setContent {
            CompositionLocalProvider(LocalFeel provides feel) {
                val ctx = LocalContext.current
                var screen by remember {
                    val on = ReelCounterService.isEnabled(ctx)
                    mutableStateOf(
                        when {
                            !ReelStore.onboarded -> "onboarding"
                            !on && (openFix || ReelStore.everEnabled) -> "fix"
                            !on && !ReelStore.disclosureAccepted -> "enable"
                            else -> "home"
                        }
                    )
                }
                AnimatedContent(screen, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) }, label = "root") { s ->
                    when (s) {
                        "onboarding" -> Onboarding(onFinish = { limit -> ReelStore.limit = limit; ReelStore.onboarded = true; screen = if (ReelCounterService.isEnabled(ctx)) "home" else "enable" })
                        "enable" -> EnableCounting(onEnabled = { screen = "home" }, onSkip = { screen = "home" })
                        "fix" -> FixCounting(onFixed = { screen = "home" }, onLater = { screen = "home" })
                        else -> Home(onFixPermission = { screen = if (ReelStore.everEnabled) "fix" else "enable" })
                    }
                }
            }
        }
    }

    override fun onDestroy() { feel.release(); super.onDestroy() }

    companion object { const val EXTRA_OPEN = "open" }
}
