package com.pip.app.onboarding

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import com.pip.app.ui.LocalUiScale
import com.pip.app.ui.uiScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.pip.app.R
import com.pip.app.feel.Feel
import com.pip.app.feel.LocalFeel
import com.pip.app.particles.Particles
import com.pip.app.particles.Shapes
import com.pip.app.particles.mix
import com.pip.app.pip.Mood
import com.pip.app.pip.Pip
import com.pip.app.ui.Pc
import com.pip.app.ui.Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

// ---------------------------------------------------------------- story model
private const val SPLASH = 0; private const val WELCOME = 1; private const val MEET = 2; private const val BEFORE = 3
private const val Q1 = 4; private const val Q5 = 8; private const val REVEAL = 9; private const val REMEMBER = 10
private const val COST = 11; private const val TEN = 12; private const val TURN = 13; private const val LIMIT = 14
private const val COMMIT = 15; private const val DONE = 16

private data class Q(val text: String, val options: List<String>, val multi: Boolean = false)
private val questions = listOf(
    Q("Which app eats most of your [time]?", listOf("Instagram Reels", "YouTube Shorts", "Moj / Josh / TikTok", "All of them")),
    Q("When do you scroll the [most]?", listOf("In bed at night", "When I'm bored", "During study or work", "First thing in the morning")),
    Q("How do you [feel] after an hour of reels?", listOf("Tired", "Guilty", "Empty", "Anxious", "I feel fine"), multi = true),
    Q("What would you do with [more time]?", listOf("Study / build my career", "Get fit", "Learn a new skill", "Start something of my own", "Be with family & friends")),
    Q("Guess: how many reels did you watch [yesterday]?", listOf("About 100", "About 200", "About 300", "500 or more")),
)
private val dreamWord = listOf("career", "fitness", "new skill", "big idea", "people")

private class Story {
    var beat by mutableIntStateOf(SPLASH)
    var stage by mutableIntStateOf(0)
    val answers = mutableStateListOf<Set<Int>>().apply { repeat(5) { add(emptySet()) } }
    var limit by mutableIntStateOf(40)
    /** Screen-space centre of the current beat's focal element, so particles line up with UI. */
    var focus by mutableStateOf<Offset?>(null)
    val reelsPerDay: Int get() = when (answers[4].firstOrNull()) { 0 -> 100; 1 -> 200; 3 -> 500; else -> 300 }
    /** ~30 s per reel incl. swipes & pauses */
    val daysPerYear: Float get() = reelsPerDay * 365f * 30f / 3600f / 24f
    val monthsPerYear: Float get() = daysPerYear / 30f
    val dream: String get() = dreamWord[answers[3].firstOrNull() ?: 0]
    fun go(b: Int) { beat = b; stage = 0; focus = null }
    fun setFocus(o: Offset) { val f = focus; if (f == null || (f - o).getDistance() > 3f) focus = o }
}

private fun particleMonths(m: Float): String = when {
    m < 0.95f -> "${(m * 30).roundToInt()}\ndays"
    m < 1.15f -> "1\nmonth"
    else -> "${"%.1f".format(m).trimEnd('0').trimEnd('.')}\nmonths"
}

private fun monthsText(m: Float): String = when {
    m < 0.95f -> "${(m * 30).roundToInt()} days"
    m < 1.15f -> "1 month"
    else -> "${"%.1f".format(m).trimEnd('0').trimEnd('.')} months"
}

// ---------------------------------------------------------------- root
@Composable
fun Onboarding(startBeat: Int = 0, startStage: Int = 0, onFinish: (limit: Int) -> Unit = {}) {
    val feel = LocalFeel.current
    val ctx = LocalContext.current
    val story = remember { Story().apply { if (startBeat > 0) { beat = startBeat; stage = startStage; answers[4] = setOf(2) } } }
    val ps = remember { Particles(1800) }
    var tick by remember { mutableLongStateOf(0L) }
    val stars = remember { List(110) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 6f) } }
    val face: Typeface? = remember { ResourcesCompat.getFont(ctx, R.font.bricolage) }
    val scope = rememberCoroutineScope()
    var flood by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) { while (true) withFrameNanos { ps.step(); tick = it } }
    BackHandler(story.beat > WELCOME && story.beat != COMMIT) {
        feel.tap()
        if (story.stage > 0) story.stage-- else story.go(story.beat - 1)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Pc.Bg)) {
        val d = LocalDensity.current
        val W = constraints.maxWidth.toFloat(); val H = constraints.maxHeight.toFloat()
        val k = uiScale(W / d.density, H / d.density)
        fun dp(v: Float) = v * d.density * k
        ps.initScatter(W, H)

        // ---- scenes: give the particle field a new shape for each beat/stage
        LaunchedEffect(story.beat, story.stage, W, H, story.focus) {
            val c = Offset(W / 2, H * 0.5f)
            val sand = Color(0xFFB1A797); val amber = Pc.Amber; val coral = Pc.Coral
            ps.marquee = false; ps.jitter = 0.6f; ps.center = c; ps.spin = 0f
            when (story.beat) {
                SPLASH -> { ps.center = Offset(W / 2, H * 0.42f); ps.spin = 0.002f }
                else -> {}
            }
            when (story.beat) {
                SPLASH -> ps.morph(Shapes.ring(Offset(W / 2, H * 0.42f), listOf(dp(118f), dp(132f)), listOf(70, 90)), { i, _ -> (if (i % 3 == 0) amber else sand).copy(alpha = 0.55f) }, stagger = 60)
                WELCOME -> {
                    val pc = Offset(W / 2, H * 0.36f)
                    val outline = Shapes.roundRect(pc, W * 0.5f, H * 0.42f, dp(36f), 170)
                    val halo = Shapes.roundRect(pc, W * 0.5f + dp(26f), H * 0.42f + dp(26f), dp(48f), 360).map { it + Offset((Random.nextFloat() - .5f) * dp(30f), (Random.nextFloat() - .5f) * dp(30f)) }
                    ps.morph(outline + halo, { i, _ -> if (i < 170) Pc.AmberLight else Pc.AmberDeep.copy(alpha = 0.45f) }, { i -> if (i < 170) dp(1.6f) else dp(0.7f) }, stagger = 50)
                    ps.marquee = true
                }
                MEET, BEFORE -> {
                    val pc = Offset(W / 2, H * 0.55f)
                    ps.center = pc; ps.spin = 0.0025f
                    if (story.beat == MEET && story.stage == 0) { ps.burst(Offset(W / 2, H * 0.36f), 22f); feel.play(Feel.Snd.WHOOSH, 0.6f) }
                    val radii = listOf(dp(112f), dp(120f), dp(128f), dp(136f), dp(144f))
                    ps.morph(Shapes.ring(pc, radii, listOf(80, 90, 100, 110, 120)), { i, _ -> if (i in 170..269 || i in 380..499) amber.copy(alpha = 0.9f) else sand.copy(alpha = 0.7f) }, { dp(1.3f) }, stagger = 70, swirlKick = if (story.stage == 0 && story.beat == MEET) 1.4f else 0.3f)
                }
                in Q1..Q5, LIMIT -> { ps.jitter = 1.2f; ps.morph(Shapes.scatter(W, H, 260), { _, _ -> sand.copy(alpha = 0.18f) }, { dp(0.9f) }, stagger = 80) }
                REVEAL -> {
                    val rc = story.focus ?: Offset(W / 2, H * 0.4f)
                    ps.center = rc; ps.spin = 0.0018f
                    when (story.stage) {
                        0 -> ps.morph(Shapes.disc(rc, dp(105f), dp(130f), minOf(story.reelsPerDay, 500)), { _, _ -> Color.mix(Pc.AmberLight, amber, Random.nextFloat()) }, { dp(1.6f) }, stagger = 110)
                        1 -> ps.morph(Shapes.disc(rc, dp(80f), dp(150f), 1100), { _, _ -> Color.mix(amber, coral, Random.nextFloat() * 0.6f) }, { dp(1.3f + Random.nextFloat()) }, stagger = 120)
                        else -> { ps.morph(Shapes.disc(rc, dp(72f), dp(150f), 1800), { _, _ -> val t = Random.nextFloat(); if (t < .6f) coral else if (t < .85f) Color(0xFFFF8A65) else amber }, { dp(1f + Random.nextFloat() * 1.4f) }, stagger = 140, swirlKick = 0.4f) }
                    }
                }
                REMEMBER -> ps.morph(Shapes.disc(Offset(W / 2, H * 0.62f), 0f, dp(95f), 1700), { _, _ -> if (Random.nextFloat() < .7f) coral.copy(alpha = .85f) else amber }, { dp(0.9f + Random.nextFloat()) }, stagger = 60)
                COST -> {
                    val hc = Offset(W / 2, H * 0.47f)
                    when (story.stage) {
                        0 -> ps.morph(Shapes.text(W.toInt(), H.toInt(), particleMonths(story.monthsPerYear), face, dp(150f), H * 0.43f, step = dp(4.5f).toInt()), { _, _ -> coral }, { dp(1.7f) }, stagger = 70)
                        else -> {
                            val (outline, fill) = Shapes.head(W.toInt(), H.toInt(), hc, dp(1.25f))
                            val no = outline.size
                            val st = story.stage
                            val pts = outline + fill
                            ps.morph(if (st < 3) pts else pts.mapIndexed { i, p -> if (i % 3 == 0) p + Offset((Random.nextFloat() - .5f) * dp(40f), Random.nextFloat() * dp(180f)) else p },
                                { i, p ->
                                    val inBrain = i >= no && p.y < hc.y + dp(5f)
                                    when {
                                        i < no -> Color(0xFFF2E6D0)
                                        st == 1 && inBrain -> Pc.Lilac
                                        st == 2 && inBrain -> coral
                                        st == 3 -> Color.mix(coral, Pc.AmberLight, Random.nextFloat() * .5f)
                                        else -> sand.copy(alpha = .35f)
                                    }
                                }, { i -> if (i < no) dp(1.4f) else dp(1.7f) }, stagger = 60)
                        }
                    }
                    feel.reveal()
                }
                TEN -> {
                    ps.morph(Shapes.grid(Offset(W / 2, H * 0.45f), 12, 10, dp(24f)), { _, _ -> Pc.StrokeStrong }, { dp(8.5f) }, stagger = 90, sequential = true)
                }
                TURN -> if (story.stage == 0)
                    ps.morph(Shapes.text(W.toInt(), H.toInt(), "∞", null, dp(260f), H * 0.5f, step = dp(6f).toInt(), weight = 400), { _, _ -> Color.mix(sand, coral, Random.nextFloat() * .7f) }, { dp(1.6f) }, stagger = 70, swirlKick = 0.6f)
                else {
                    ps.center = Offset(W / 2, H * 0.5f); ps.spin = 0.003f
                    ps.morph(Shapes.ring(Offset(W / 2, H * 0.5f), listOf(dp(118f), dp(126f), dp(134f), dp(142f)), listOf(90, 100, 110, 120)), { i, _ -> if (i % 7 == 0) Pc.Mint else Color.mix(Pc.AmberLight, amber, (i % 5) / 5f) }, { dp(1.4f) }, stagger = 80, swirlKick = 1f)
                    feel.play(Feel.Snd.CHIME, 0.7f)
                }
                COMMIT -> {
                    val hc = story.focus ?: Offset(W / 2, H * 0.6f)
                    ps.center = hc; ps.spin = 0.002f
                    ps.morph(Shapes.ring(hc, listOf(dp(132f), dp(142f)), listOf(110, 130)), { i, _ -> (if (i % 4 == 0) amber else sand).copy(alpha = .6f) }, { dp(1.2f) }, stagger = 60)
                }
                DONE -> {
                    ps.center = Offset(W / 2, H * 0.38f); ps.spin = 0.003f
                    ps.burst(Offset(W / 2, H * 0.4f), 30f)
                    ps.morph(Shapes.ring(Offset(W / 2, H * 0.38f), listOf(dp(120f), dp(130f), dp(140f)), listOf(110, 120, 130)), { i, _ -> listOf(Pc.Amber, Pc.Mint, Pc.AmberLight, Pc.Lilac, Pc.Coral)[i % 5] }, { dp(1.6f) }, stagger = 90, swirlKick = 1.2f)
                }
            }
        }

        // ---- background stars + particle field
        Canvas(Modifier.fillMaxSize()) {
            tick.let { }
            val tt = tick / 1_000_000_000f
            for ((sx, sy, ph) in stars) {
                val al = 0.08f + 0.22f * (0.5f + 0.5f * kotlin.math.sin(tt * 1.3f + ph))
                drawCircle(Pc.Text.copy(alpha = al), 1.2f + ph / 6f, Offset(sx * size.width, sy * size.height))
            }
            ps.draw(this)
        }

        // ---- Pip, a single persistent character that glides between placements
        PipLayer(story, W, H, k)

        // ---- per-beat content
        AnimatedContent(
            targetState = story.beat,
            transitionSpec = { (fadeIn(tween(420, 120)) + slideInVertically(tween(420, 120)) { it / 14 }) togetherWith fadeOut(tween(220)) },
            label = "beat"
        ) { b ->
            CompositionLocalProvider(LocalUiScale provides k) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 480.dp).fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                when (b) {
                    SPLASH -> Splash(story)
                    WELCOME -> Welcome(story, W, H)
                    MEET -> Meet(story)
                    BEFORE -> Before(story)
                    in Q1..Q5 -> Question(story, b - Q1)
                    REVEAL -> Reveal(story)
                    REMEMBER -> Remember(story)
                    COST -> Cost(story)
                    TEN -> TenYears(story, ps)
                    TURN -> Turn(story)
                    LIMIT -> Limit(story)
                    COMMIT -> Commit(story) { scope.launch { val a = Animatable(0f); a.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) { flood = value }; delay(900); story.go(DONE); a.animateTo(0f, tween(500)) { flood = value } } }
                    DONE -> Done(story) { onFinish(story.limit) }
                }
            }
            }
            }
        }

        // ---- circular "locked in" flood
        if (flood > 0f) {
            Canvas(Modifier.fillMaxSize()) { drawCircle(Pc.Cream, hypot(size.width, size.height) * flood, Offset(size.width / 2, size.height * 0.6f)) }
            Box(Modifier.fillMaxSize().alpha(((flood - 0.6f) * 2.5f).coerceIn(0f, 1f)), contentAlignment = Alignment.Center) {
                Text("Locked in.", style = Type.display, color = Pc.OnAccent)
            }
        }
    }
}

// ---------------------------------------------------------------- Pip placement
@Composable
private fun PipLayer(story: Story, W: Float, H: Float, k: Float) {
    val d = LocalDensity.current.density
    val b = story.beat
    // (centerX, centerY, sizeDp, alpha)
    val colLeft = (W - minOf(W, 480 * d)) / 2   // left edge of the capped content column
    val target = when (b) {
        SPLASH -> listOf(W / 2, H * 0.42f, 170f, 1f)
        MEET, BEFORE -> listOf(W / 2, H * 0.55f, 150f, 1f)
        in Q1..Q5, LIMIT -> listOf(colLeft + 20 * d + 30 * d, 128 * d, 58f, 1f)
        REVEAL, COST, TEN, COMMIT -> listOf(W / 2, H * 0.55f, 60f, 0f)
        REMEMBER -> listOf(colLeft + 20 * d + 30 * d, 128 * d, 58f, 1f)
        TURN -> if (story.stage == 0) listOf(W / 2, H * 0.5f, 40f, 0f) else listOf(W / 2, H * 0.5f, 160f, 1f)
        DONE -> listOf(W / 2, H * 0.38f, 170f, 1f)
        else -> listOf(W / 2, H * 0.36f, 40f, 0f)
    }
    val sp = spring<Float>(0.72f, 140f)
    val cx by animateFloatAsState(target[0], sp, label = "cx")
    val cy by animateFloatAsState(target[1], sp, label = "cy")
    val sz by animateFloatAsState(if (b in Q1..Q5 || b == LIMIT || b == REMEMBER) target[2] else target[2] * k, sp, label = "sz")
    val al by animateFloatAsState(target[3], tween(350), label = "al")
    val mood = when (b) { REMEMBER -> Mood.Dizzy; TURN, DONE -> Mood.Proud; BEFORE, in Q1..Q5 -> Mood.Think; else -> Mood.Happy }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.38f, 180f)) }
    if (al > 0.01f) {
        val pxSize = sz * d
        Box(
            Modifier.offset { IntOffset((cx - pxSize / 2).roundToInt(), (cy - pxSize / 2).roundToInt()) }
                .size(sz.dp).graphicsLayer { alpha = al; scaleX = pop.value; scaleY = pop.value }
        ) {
            if (b in Q1..Q5 || b == LIMIT || b == REMEMBER) Box(Modifier.fillMaxSize().clip(CircleShape).background(Pc.Card).border(1.dp, Pc.StrokeStrong, CircleShape))
            val avatar = b in Q1..Q5 || b == LIMIT || b == REMEMBER
            Pip(if (avatar) Modifier.fillMaxSize().padding(3.dp).clip(CircleShape) else Modifier.fillMaxSize(), mood = mood, rot = if (b == REMEMBER) 0.6f else 0f, face = avatar)
        }
    }
}

// ---------------------------------------------------------------- beats
@Composable
private fun Splash(story: Story) {
    val feel = LocalFeel.current
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(250); feel.play(Feel.Snd.CHIME, 0.55f); a.animateTo(1f, spring(0.5f, 120f)); delay(1500); story.go(WELCOME) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(300.dp * LocalUiScale.current))
        Text("pip", style = Type.hero, color = Pc.Amber, modifier = Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 30f })
        Text("your reel-free buddy", style = Type.body, color = Pc.Text2, modifier = Modifier.alpha(a.value))
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun Welcome(story: Story, W: Float, H: Float) = BoxWithConstraints(Modifier.fillMaxSize()) { WelcomeInner(story, W, H, constraints.maxWidth.toFloat()) }

@Composable
private fun WelcomeInner(story: Story, W: Float, H: Float, boxW: Float) {
    val d = LocalDensity.current
    var count by remember { mutableIntStateOf(97) }
    LaunchedEffect(Unit) { while (true) { delay(650); count += Random.nextInt(1, 4) } }
    val inf = rememberInfiniteTransition(label = "w")
    val shimmer by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "sh")
    Box(Modifier.fillMaxSize()) {
        // faux reel screen inside the particle phone
        with(d) {
            val pw = W * 0.5f - 14.dp.toPx(); val ph = H * 0.42f - 14.dp.toPx()
            Box(
                Modifier.offset { IntOffset((boxW / 2 - pw / 2).roundToInt(), (H * 0.36f - ph / 2 - 12.dp.toPx() - 24.dp.toPx()).roundToInt()) }
                    .size(pw.toDp(), ph.toDp()).clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3A2A16), Color(0xFF1A1512), Color(0xFF2A1D2A)), start = Offset(0f, shimmer * 900f), end = Offset(600f, 900f + shimmer * 900f)))
            ) {
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 18.dp).clip(RoundedCornerShape(20.dp)).background(Pc.AmberTint).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Pip(Modifier.size(24.dp).clip(CircleShape), mood = if (count > 130) Mood.Dizzy else Mood.Happy, rot = ((count - 97) / 80f).coerceIn(0f, 1f), face = true)
                    Spacer(Modifier.width(6.dp))
                    AnimatedContent(count, transitionSpec = { slideInVertically { -it } togetherWith fadeOut() }, label = "c") { Text("$it", style = Type.label, color = Pc.Amber) }
                }
                Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(3) { Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("pip", style = Type.h2, color = Pc.Amber)
            Text("🌐  English", style = Type.caption, color = Pc.Text, modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Pc.Card).padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(styled("See how many reels you [really] watch"), style = Type.h1, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Instagram · YouTube Shorts · Moj · Josh", style = Type.caption, color = Pc.Muted)
            Spacer(Modifier.height(22.dp))
            PrimaryButton("Get started") { story.go(MEET) }
        }
    }
}

@Composable
private fun TapToContinue(visible: Boolean) {
    val inf = rememberInfiniteTransition(label = "t")
    val a by inf.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "ta")
    AnimatedVisibility(visible, enter = fadeIn(tween(500))) { Text("Tap to continue", style = Type.caption, color = Pc.Text2.copy(alpha = a)) }
}

@Composable
private fun tapAnywhere(enabled: Boolean, onTap: () -> Unit): Modifier {
    val feel = LocalFeel.current
    return Modifier.pointerInput(enabled) { if (enabled) detectTapGestures { feel.tap(); onTap() } }
}

@Composable
private fun Meet(story: Story) {
    var done0 by remember { mutableStateOf(false) }
    var done1 by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().then(tapAnywhere(done0 && (story.stage == 0 || done1)) { if (story.stage == 0) story.stage = 1 else story.go(BEFORE) }), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(80.dp * LocalUiScale.current))
        Typewriter("Hi, I'm [Pip]", Type.display, startDelay = 700, onDone = { done0 = true })
        Spacer(Modifier.height(12.dp))
        if (story.stage >= 1) Typewriter("I count your reels and help you [win your time back].", Type.bodyL, color = Pc.Text2, onDone = { done1 = true })
        Spacer(Modifier.weight(1f))
        TapToContinue(done0 && (story.stage == 0 || done1))
    }
}

@Composable
private fun Before(story: Story) {
    var done by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(80.dp * LocalUiScale.current))
        Typewriter("Before I start counting, answer [5 quick questions]", Type.h1, onDone = { done = true })
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(done, enter = fadeIn() + slideInVertically { it / 2 }) { PrimaryButton("Okay") { story.go(Q1) } }
    }
}

@Composable
private fun Question(story: Story, qi: Int) {
    val q = questions[qi]
    var showOptions by remember(qi) { mutableStateOf(false) }
    val sel = story.answers[qi]
    Column(Modifier.fillMaxSize()) {
        StepProgress((qi + 1) / 6f)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(70.dp))
            ChatBubble(q.text, Modifier.weight(1f), onDone = { showOptions = true })
        }
        Spacer(Modifier.height(22.dp))
        if (q.multi) AnimatedVisibility(showOptions) { Text("Pick all that apply", style = Type.caption, color = Pc.Muted, modifier = Modifier.padding(bottom = 8.dp)) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            q.options.forEachIndexed { i, o ->
                OptionCard(o, i in sel, i, showOptions, q.multi) {
                    story.answers[qi] = if (q.multi) (if (i in sel) sel - i else sel + i) else setOf(i)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("Continue", enabled = sel.isNotEmpty()) { story.go(if (qi == 4) REVEAL else Q1 + qi + 1) }
    }
}

@Composable
private fun Reveal(story: Story) {
    val feel = LocalFeel.current
    val per = story.reelsPerDay.toLong()
    val st = story.stage
    val (num, label) = when (st) { 0 -> per to "reels a day"; 1 -> per * 7 to "reels a week"; else -> per * 365 to "reels a year" }
    val from = when (st) { 0 -> 0L; 1 -> per; else -> per * 7 }
    var counted by remember(st) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.height(340.dp * LocalUiScale.current), contentAlignment = Alignment.Center) {
            Column(Modifier.onGloballyPositioned { story.setFocus(it.boundsInRoot().center) }, horizontalAlignment = Alignment.CenterHorizontally) {
                CountUp(from, num, if (st == 2) 2600 else 1500, Type.display.copy(fontSize = if (st == 2) 46.sp else 52.sp), if (st == 2) Pc.Coral else Pc.Amber,
                    onDone = { counted = true; if (st == 2) feel.reveal() else feel.click(0.5f) })
                Text(label, style = Type.bodyL, color = Pc.Text)
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.height(64.dp)) {
            if (counted) Typewriter(
                when (st) { 0 -> "That's just [one day]."; 1 -> "Every week, a small library of videos."; else -> "{${fmt(num)}} reels. All made by [other people]." },
                Type.bodyL, color = Pc.Text2
            )
        }
        Spacer(Modifier.weight(0.6f))
        AnimatedVisibility(counted, enter = fadeIn() + slideInVertically { it / 2 }) { PrimaryButton("Continue") { if (st < 2) story.stage++ else story.go(REMEMBER) } }
    }
}

@Composable
private fun Remember(story: Story) {
    val feel = LocalFeel.current
    var show by remember { mutableStateOf(false) }
    var picked by remember { mutableIntStateOf(-1) }
    LaunchedEffect(picked) { if (picked >= 0) { delay(700); feel.reveal(); story.go(COST) } }
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(24.dp + 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(70.dp))
            ChatBubble("Out of all those reels… how many do you actually [remember]?", Modifier.weight(1f), onDone = { show = true })
        }
        Spacer(Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Honestly, none", "Only a few").forEachIndexed { i, o -> OptionCard(o, picked == i, i, show) { picked = i } }
        }
    }
}

@Composable
private fun Cost(story: Story) {
    val st = story.stage
    val captions = listOf(
        "of your life, [every single year]",
        "{You sleep less.} Your brain never switches off.",
        "{You can't focus.} Your attention gets shorter and shorter.",
        "Your [${story.dream}] keeps waiting. {Again.}",
    )
    var typed by remember(st) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().then(tapAnywhere(typed) { if (st < 3) story.stage++ else story.go(TEN) }), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text(styled("All those reels are [costing you]"), style = Type.h2, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        Box(Modifier.height(90.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnimatedContent(st, transitionSpec = { fadeIn(tween(400, 200)) togetherWith fadeOut(tween(200)) }, label = "cap") { s ->
                Typewriter(captions[s], Type.bodyL, color = Pc.Text, startDelay = 500, onDone = { typed = true })
            }
        }
        Spacer(Modifier.height(16.dp))
        TapToContinue(typed)
    }
}

@Composable
private fun TenYears(story: Story, ps: Particles) {
    val feel = LocalFeel.current
    val total = (story.monthsPerYear * 10).roundToInt().coerceIn(1, 120)
    var filled by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1500)
        for (k in 0 until total) { ps.setSlotColor(k, Pc.Coral); filled = k + 1; feel.countTick(k / total.toFloat()); delay(if (total > 30) 45 else 110) }
        feel.reveal(); done = true
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Typewriter("Over the next [10 years]…", Type.h2)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.height(36.dp)) { if (done) Typewriter("that's {${monthsText(total.toFloat())}} of your life", Type.h2) }
        Spacer(Modifier.weight(1f))
        Text("Each dot is one month", style = Type.caption, color = Pc.Muted)
        Spacer(Modifier.height(80.dp * LocalUiScale.current))
        AnimatedVisibility(done, enter = fadeIn() + slideInVertically { it / 2 }) { PrimaryButton("Continue") { story.go(TURN) } }
    }
}

@Composable
private fun Turn(story: Story) {
    var typed by remember(story.stage) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().then(tapAnywhere(typed && story.stage == 0) { story.stage = 1 }), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp * LocalUiScale.current))
        if (story.stage == 0) {
            Typewriter("It's [not your fault].", Type.display)
            Spacer(Modifier.height(12.dp))
            Typewriter("Reels are built to never end. Thousands of engineers work every day to keep you scrolling.", Type.bodyL, color = Pc.Text2, startDelay = 900, onDone = { typed = true })
            Spacer(Modifier.weight(1f)); TapToContinue(typed)
        } else {
            Typewriter("But you can [take it back].", Type.display, onDone = { typed = true })
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(typed, enter = fadeIn() + slideInVertically { it / 2 }) { PrimaryButton("I'm ready") { story.go(LIMIT) } }
        }
    }
}

@Composable
private fun Limit(story: Story) {
    val feel = LocalFeel.current
    LaunchedEffect(Unit) { val want = story.reelsPerDay * 0.2f; story.limit = listOf(20, 40, 60, 100).minBy { kotlin.math.abs(it - want) } }
    val bump = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    fun change(v: Int) { val nv = v.coerceIn(10, 200); if (nv != story.limit) { story.limit = nv; feel.tick(0.5f); feel.play(Feel.Snd.TICK, 0.6f, 0.8f + nv / 200f); scope.launch { bump.snapTo(1.12f); bump.animateTo(1f, spring(0.4f, 500f)) } } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        StepProgress(1f)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Spacer(Modifier.width(70.dp)); ChatBubble("Let's set your daily reel [limit].", Modifier.weight(1f)) }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StepBtn("–") { change(story.limit - 10) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${story.limit}", style = Type.hero, color = Pc.Text, modifier = Modifier.scale(bump.value))
                Text("reels / day", style = Type.body, color = Pc.Text2)
            }
            StepBtn("+") { change(story.limit + 10) }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(20, 40, 60, 100).forEach { v ->
                val on = story.limit == v
                Squish(true, { change(v) }, sound = false) { m ->
                    Text("$v", style = Type.label, color = if (on) Pc.Amber else Pc.Text2, modifier = m.clip(RoundedCornerShape(16.dp)).background(if (on) Pc.AmberTint else Pc.Card).border(1.dp, if (on) Pc.Amber else Color.Transparent, RoundedCornerShape(16.dp)).padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("You watch ~${story.reelsPerDay} now. Cutting to ${story.limit} gives back ${((story.reelsPerDay - story.limit).coerceAtLeast(0) * 30 / 60)} min a day.", style = Type.body, color = Pc.Amber, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        PrimaryButton("Set my limit") { story.go(COMMIT) }
    }
}

@Composable
private fun StepBtn(t: String, onClick: () -> Unit) {
    Squish(true, onClick, sound = false) { m ->
        Box(m.size(58.dp).clip(CircleShape).background(Pc.Card).border(1.dp, Pc.StrokeStrong, CircleShape), contentAlignment = Alignment.Center) { Text(t, style = Type.h1, color = Pc.Text) }
    }
}

@Composable
private fun Commit(story: Story, onLocked: () -> Unit) {
    var p by remember { mutableStateOf(0f) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Press and hold", style = Type.caption, color = Pc.Muted)
        Spacer(Modifier.height(40.dp * LocalUiScale.current))
        Text("Lock it in", style = Type.display, color = Pc.Text)
        Spacer(Modifier.height(10.dp))
        Typewriter("Hold to promise yourself: max [${story.limit} reels] a day.", Type.bodyL, color = Pc.Text2)
        Spacer(Modifier.weight(1f))
        HoldToCommit(Modifier.size(220.dp * LocalUiScale.current).onGloballyPositioned { story.setFocus(it.boundsInRoot().center) }, onProgress = { p = it }, onDone = onLocked) {
            Pip(Modifier.size(130.dp * LocalUiScale.current), mood = if (p > 0.7f) Mood.Proud else Mood.Happy, bounce = p)
        }
        Spacer(Modifier.height(18.dp))
        Text(if (p > 0f) "Keep holding… ${(p * 100).toInt()}%" else " ", style = Type.label, color = Pc.Amber)
        Spacer(Modifier.weight(0.7f))
    }
}

@Composable
private fun Done(story: Story, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f)); Spacer(Modifier.height(370.dp * LocalUiScale.current))
        Typewriter("Pip is ready to count 🎉", Type.h1)
        Spacer(Modifier.height(8.dp))
        Text("Next: let Pip see when reels are on screen, so counting can start.", style = Type.body, color = Pc.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        PrimaryButton("Continue") { onContinue() }
        GhostButton("Replay the story") { story.answers.indices.forEach { story.answers[it] = emptySet() }; story.go(SPLASH) }
    }
}
