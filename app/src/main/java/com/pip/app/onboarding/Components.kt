package com.pip.app.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pip.app.feel.Feel
import com.pip.app.feel.LocalFeel
import com.pip.app.ui.Pc
import com.pip.app.ui.Type
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

val inFormat: NumberFormat = NumberFormat.getInstance(Locale("en", "IN"))
fun fmt(n: Long): String = inFormat.format(n)

/** Squishy press: scales down while held, springs back, gentle tap feel. */
fun Modifier.press(enabled: Boolean = true, feel: Feel, sound: Boolean = true, onClick: () -> Unit): Modifier = this.then(
    Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectTapGestures(onTap = { if (sound) feel.tap(); onClick() })
    }
)

@Composable
fun Squish(enabled: Boolean, onClick: () -> Unit, sound: Boolean = true, content: @Composable (Modifier) -> Unit) {
    val feel = LocalFeel.current
    var down by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (down) 0.95f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "sq")
    content(
        Modifier.scale(s).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = { down = true; tryAwaitRelease(); down = false },
                onTap = { if (sound) feel.tap(); onClick() }
            )
        }
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val a by animateFloatAsState(if (enabled) 1f else 0f, tween(300), label = "en")
    Squish(enabled, onClick) { m ->
        Box(
            modifier.then(m).fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp))
                .background(Pc.Card)
                .background(Brush.verticalGradient(listOf(Pc.AmberLight, Pc.Amber)), alpha = a),
            contentAlignment = Alignment.Center
        ) { Text(text, style = Type.label, color = if (enabled) Pc.OnAccent else Pc.Muted) }
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Squish(true, onClick) { m ->
        Box(modifier.then(m).fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) { Text(text, style = Type.label, color = Pc.Text2) }
    }
}

/** Parses "[amber]" and "{coral}" markup. */
fun styled(text: String, visible: Int = Int.MAX_VALUE, base: Color = Pc.Text): AnnotatedString = buildAnnotatedString {
    var shown = 0
    var mode = 0
    val total = text.count { it != '[' && it != ']' && it != '{' && it != '}' }
    val vis = visible.coerceAtMost(total)
    for (ch in text) {
        when (ch) {
            '[' -> { mode = 1; continue }; '{' -> { mode = 2; continue }
            ']', '}' -> { mode = 0; continue }
        }
        if (shown >= vis) break
        val tail = vis - shown // chars from the typing head
        val fade = if (vis < total && tail <= 3) 0.25f + 0.25f * (tail - 1) else 1f
        val col = when (mode) { 1 -> Pc.Amber; 2 -> Pc.Coral; else -> base }
        withStyle(SpanStyle(color = col.copy(alpha = fade))) { append(ch) }
        shown++
    }
}

private fun plainLen(t: String) = t.count { it != '[' && it != ']' && it != '{' && it != '}' }

/** Typewriter with soft trailing fade + quiet blips. */
@Composable
fun Typewriter(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Pc.Text,
    align: TextAlign = TextAlign.Center,
    msPerChar: Long = 26,
    startDelay: Long = 0,
    onDone: () -> Unit = {},
) {
    val feel = LocalFeel.current
    var n by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        delay(startDelay)
        val len = plainLen(text)
        while (n < len) { n++; if (n % 3 == 0) feel.play(Feel.Snd.TYPE, 0.35f, 0.95f + (n % 5) * 0.03f); delay(msPerChar) }
        onDone()
    }
    Text(styled(text, n, color), style = style, textAlign = align, modifier = modifier)
}

@Composable
fun ChatBubble(text: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    Box(
        modifier.clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp))
            .background(Pc.Card).padding(horizontal = 16.dp, vertical = 13.dp)
    ) { Typewriter(text, Type.bodyL, align = TextAlign.Start, msPerChar = 22, onDone = onDone) }
}

/** Option card that slides/fades in with a stagger, pops on select. */
@Composable
fun OptionCard(label: String, selected: Boolean, index: Int, show: Boolean, multi: Boolean = false, onClick: () -> Unit) {
    val feel = LocalFeel.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(show) { if (show) { delay(index * 70L); appear.animateTo(1f, spring(0.7f, 260f)) } }
    val pop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val bg by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "sel")
    Squish(show, {
        feel.pick(); onClick(); scope.launch { pop.snapTo(0.96f); pop.animateTo(1f, spring(0.35f, 500f)) }
    }, sound = false) { m ->
        Row(
            m.graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 40f; scaleX = pop.value; scaleY = pop.value }
                .fillMaxWidth().height(62.dp).clip(RoundedCornerShape(18.dp))
                .background(Pc.Card).background(Pc.AmberTint.copy(alpha = bg))
                .border(1.5.dp, Pc.Amber.copy(alpha = bg), RoundedCornerShape(18.dp))
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = Type.label, color = Pc.Text)
            Box(
                Modifier.size(22.dp).clip(if (multi) RoundedCornerShape(6.dp) else CircleShape)
                    .border(2.dp, Pc.StrokeStrong.copy(alpha = 1f - bg), if (multi) RoundedCornerShape(6.dp) else CircleShape)
                    .background(Pc.Amber.copy(alpha = bg)),
                contentAlignment = Alignment.Center
            ) { if (selected) Text("✓", style = Type.caption, color = Pc.OnAccent) }
        }
    }
}

@Composable
fun StepProgress(p: Float, modifier: Modifier = Modifier) {
    val v by animateFloatAsState(p, spring(0.8f, 120f), label = "prog")
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Pc.CardHover)) {
        Box(Modifier.fillMaxWidth(v).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Pc.Text))
    }
}

/** Count-up that eases out; calls onTick so particles/feel can follow. */
@Composable
fun CountUp(from: Long, to: Long, durationMs: Int, style: TextStyle, color: Color, onTick: (Float) -> Unit = {}, onDone: () -> Unit = {}) {
    val feel = LocalFeel.current
    var v by remember(to) { mutableStateOf(from) }
    LaunchedEffect(to) {
        val anim = Animatable(0f)
        var lastTick = 0
        anim.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing)) {
            v = from + ((to - from) * value).toLong()
            val bucket = (value * 28).toInt()
            if (bucket != lastTick) { lastTick = bucket; feel.countTick(value) }
            onTick(value)
        }
        onDone()
    }
    Text(fmt(v), style = style, color = color, textAlign = TextAlign.Center)
}

/**
 * Hold to commit: progress ring fills while held, haptic pulses speed up and strengthen,
 * releases early rewind smoothly. Completing calls onDone.
 */
@Composable
fun HoldToCommit(modifier: Modifier = Modifier, onProgress: (Float) -> Unit = {}, onDone: () -> Unit, inner: @Composable () -> Unit) {
    val feel = LocalFeel.current
    val prog = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var done by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (prog.value > 0f && !done) 0.94f else 1f, spring(0.5f, 400f), label = "hp")
    LaunchedEffect(prog.value) { onProgress(prog.value) }
    Box(
        modifier.scale(press).pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown()
                if (done) return@awaitEachGesture
                job?.cancel()
                job = scope.launch {
                    launch {
                        while (isActive && !done) {
                            val p = prog.value
                            feel.play(Feel.Snd.PULSE, 0.25f + p * 0.5f, 0.8f + p * 0.6f); feel.tick(0.3f + p * 0.7f)
                            delay((260 - p * 190).toLong())
                        }
                    }
                    prog.animateTo(1f, tween(((1f - prog.value) * 2200).toInt().coerceAtLeast(1)))
                    done = true; feel.success(); onDone()
                }
                do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed })
                if (!done) { job?.cancel(); scope.launch { prog.animateTo(0f, tween(400)) } }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val sw = 9.dp.toPx()
            drawCircle(Pc.Stroke, radius = size.minDimension / 2 - sw, style = Stroke(sw))
            drawArc(
                Brush.sweepGradient(listOf(Pc.AmberLight, Pc.Amber, Pc.AmberDeep, Pc.AmberLight)), -90f, 360f * prog.value, false,
                topLeft = Offset(sw, sw), size = Size(size.width - 2 * sw, size.height - 2 * sw), style = Stroke(sw, cap = StrokeCap.Round)
            )
            drawCircle(Pc.AmberTint, radius = size.minDimension / 2 - sw * 2.6f)
        }
        inner()
    }
}
