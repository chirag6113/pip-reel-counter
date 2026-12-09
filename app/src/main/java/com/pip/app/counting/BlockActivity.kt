package com.pip.app.counting

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import com.pip.app.feel.Feel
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
import kotlin.random.Random

/**
 * Full-screen lock shown over a reel app once today's limit is used up.
 * Started by [ReelCounterService] (accessibility services may start activities from the background).
 */
class BlockActivity : ComponentActivity() {
    private lateinit var feel: Feel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReelStore.init(this)
        feel = Feel(this)
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: ""
        setContent {
            CompositionLocalProvider(LocalFeel provides feel) {
                LockScreen(
                    appLabel = ReelApps.labels[pkg] ?: "Reels",
                    onClose = { goHome() },
                    onUnlocked = { ReelStore.grantMore(5); finish(); overridePendingTransition(0, android.R.anim.fade_out) },
                )
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    override fun onResume() { super.onResume(); visible = true }
    override fun onPause() { super.onPause(); visible = false }
    override fun onStop() {
        super.onStop()
        // Leaving the lock any other way than "5 more" must not reveal the reel underneath.
        if (!isFinishing) finish()
    }
    override fun onDestroy() { feel.release(); super.onDestroy() }

    companion object {
        const val EXTRA_PKG = "pkg"
        @Volatile var visible = false
    }
}

@Composable
private fun LockScreen(appLabel: String, onClose: () -> Unit, onUnlocked: () -> Unit) {
    val feel = LocalFeel.current
    val appName = appLabel.substringBefore(' ')
    val pipSize = (LocalConfiguration.current.screenHeightDp * 0.24f).coerceIn(110f, 200f).dp
    val limit = ReelStore.effectiveLimit
    val waitTotal = remember { ReelStore.nextWaitSeconds() }
    var waiting by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(waitTotal) }
    BackHandler { feel.tap(); onClose() }

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { feel.reveal(); enter.animateTo(1f, spring(0.55f, 140f)) }
    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        while (left > 0) { delay(1000); left--; feel.tick(0.3f); feel.play(Feel.Snd.TICK, 0.35f, 0.8f) }
        feel.play(Feel.Snd.CHIME, 0.6f); feel.click(0.7f)
    }

    val stars = remember { List(70) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 6f) } }
    val inf = rememberInfiniteTransition(label = "lock")
    val tw by inf.animateFloat(0f, 6.28f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "tw")
    val breath by inf.animateFloat(0.82f, 1.12f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "breath")

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A1214), Pc.Bg, Pc.Bg)))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            for ((x, y, p) in stars) drawCircle(Pc.Text.copy(alpha = 0.08f + 0.18f * (0.5f + 0.5f * kotlin.math.sin(tw + p))), 1.3f, Offset(x * size.width, y * size.height))
        }
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp).fillMaxSize().systemBarsPadding().padding(20.dp).graphicsLayer { alpha = enter.value; translationY = (1 - enter.value) * 60f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🔒  $appLabel locked", style = Type.caption, color = Pc.Coral,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Pc.CoralTint).padding(horizontal = 12.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                if (waiting) Box(Modifier.size(pipSize * 1.2f).graphicsLayer { scaleX = breath; scaleY = breath }.clip(RoundedCornerShape(115.dp)).background(Pc.AmberTint.copy(alpha = 0.6f)))
                Pip(Modifier.size(pipSize), mood = if (waiting) Mood.Calm else Mood.Dizzy, rot = if (waiting) 0f else 0.3f)
            }
            Spacer(Modifier.height(18.dp))
            AnimatedContent(waiting, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }, label = "t") { w ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!w) {
                        Text(styled("That's {$limit reels} for today"), style = Type.display, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text("Pip needs a break. Reels unlock at midnight — your DMs and feed still work.", style = Type.bodyL, color = Pc.Text2, textAlign = TextAlign.Center)
                    } else {
                        Text(if (left > 0) (if ((left / 4) % 2 == 0) "Breathe in…" else "Breathe out…") else "Okay. 5 more, then rest.", style = Type.h1, color = Pc.Text, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text("Is this really how you want to spend the next few minutes?", style = Type.bodyL, color = Pc.Text2, textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Close $appName") { onClose() }
                if (!waiting) {
                    Squish(true, { waiting = true }) { m ->
                        Box(m.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp)).background(Pc.Card).border(1.dp, Pc.StrokeStrong, RoundedCornerShape(29.dp)), contentAlignment = Alignment.Center) {
                            Text("5 more reels · wait ${waitTotal}s", style = Type.label, color = Pc.Text)
                        }
                    }
                } else {
                    val p = 1f - left / waitTotal.toFloat()
                    Squish(left == 0, onUnlocked) { m ->
                        Box(m.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp)).background(Pc.Card).border(1.dp, Pc.StrokeStrong, RoundedCornerShape(29.dp))) {
                            Box(Modifier.fillMaxWidth(p).height(58.dp).background(Pc.AmberTint))
                            Text(if (left > 0) "Wait ${left}s…" else "Unlock 5 more reels", style = Type.label, color = if (left > 0) Pc.Text2 else Pc.Amber, modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
                GhostButton("I'm done for today") { onClose() }
            }
        }
    }
}
