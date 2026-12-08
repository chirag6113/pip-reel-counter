package com.pip.app.pip

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Mood { Happy, Dizzy, Proud, Sad }

private val Ink = Color(0xFF3A2208)
private val Leaf = Color(0xFF7BC86C)
private val LeafDark = Color(0xFF4E9A45)

/**
 * Pip, drawn in code so every part can animate: idle bob, breathing squash, blinking,
 * leaf sway, and mood (happy / dizzy / proud / sad). `rot` = 0..1 how "rotten" Pip looks.
 */
@Composable
fun Pip(modifier: Modifier = Modifier, mood: Mood = Mood.Happy, rot: Float = 0f, bounce: Float = 0f) {
    val t = rememberInfiniteTransition(label = "pip")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase")
    val blink by t.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "blink")
    Canvas(modifier) { drawPip(mood, rot, phase, blink, bounce) }
}

fun DrawScope.drawPip(mood: Mood, rot: Float, phase: Float, blink: Float, bounce: Float) {
    val s = size.minDimension
    val cx = size.width / 2
    val bob = sin(phase) * s * 0.018f - bounce * s * 0.08f
    val breathe = 1f + sin(phase * 2) * 0.012f + bounce * 0.06f
    val bodyW = s * 0.74f
    val bodyH = s * 0.64f
    val bodyTop = size.height * 0.30f + bob
    val ink = s * 0.032f
    val top = lerp(Color(0xFFFFE1A3), Color(0xFFD9CBBE), rot)
    val bottom = lerp(Color(0xFFFFA94D), Color(0xFFB5A190), rot)

    // shadow
    drawOval(Color.Black.copy(alpha = 0.25f), Offset(cx - bodyW * 0.34f, size.height * 0.92f), Size(bodyW * 0.68f, s * 0.05f))

    scale(2f - breathe, breathe, pivot = Offset(cx, bodyTop + bodyH)) {
        // leaf + stem (sways)
        val sway = sin(phase) * 8f + if (mood == Mood.Sad || mood == Mood.Dizzy) 28f else 0f
        rotate(sway, pivot = Offset(cx, bodyTop + s * 0.02f)) {
            drawLine(Ink, Offset(cx, bodyTop + s * 0.03f), Offset(cx + s * 0.01f, bodyTop - s * 0.09f), ink, StrokeCap.Round)
            val leaf = Path().apply {
                moveTo(cx + s * 0.01f, bodyTop - s * 0.07f)
                cubicTo(cx + s * 0.06f, bodyTop - s * 0.2f, cx + s * 0.2f, bodyTop - s * 0.18f, cx + s * 0.2f, bodyTop - s * 0.17f)
                cubicTo(cx + s * 0.17f, bodyTop - s * 0.06f, cx + s * 0.07f, bodyTop - s * 0.04f, cx + s * 0.01f, bodyTop - s * 0.07f)
                close()
            }
            val leafCol = lerp(Leaf, Color(0xFF9A9A7A), rot)
            drawPath(leaf, leafCol)
            drawPath(leaf, Ink, style = Stroke(ink * 0.8f))
            drawLine(lerp(LeafDark, Color(0xFF7A7A62), rot), Offset(cx + s * 0.03f, bodyTop - s * 0.08f), Offset(cx + s * 0.15f, bodyTop - s * 0.155f), ink * 0.45f, StrokeCap.Round)
        }
        // body
        val bodyRect = Offset(cx - bodyW / 2, bodyTop) to Size(bodyW, bodyH)
        drawOval(Brush.verticalGradient(listOf(top, bottom), bodyTop, bodyTop + bodyH), bodyRect.first, bodyRect.second)
        // rot spots
        if (rot > 0.05f) {
            val spot = Color(0xFF8E9B7A).copy(alpha = 0.55f * rot)
            drawCircle(spot, s * 0.035f, Offset(cx - bodyW * 0.28f, bodyTop + bodyH * 0.35f))
            drawCircle(spot, s * 0.025f, Offset(cx + bodyW * 0.3f, bodyTop + bodyH * 0.62f))
            drawCircle(spot, s * 0.02f, Offset(cx + bodyW * 0.12f, bodyTop + bodyH * 0.2f))
        }
        // gloss
        drawOval(Color.White.copy(alpha = 0.35f), Offset(cx - bodyW * 0.3f, bodyTop + bodyH * 0.1f), Size(bodyW * 0.22f, bodyH * 0.14f))
        drawOval(Ink, bodyRect.first, bodyRect.second, style = Stroke(ink))

        // arms
        val armY = bodyTop + bodyH * 0.55f
        val wave = if (mood == Mood.Happy) sin(phase * 2) * 18f else 0f
        val armUp = mood == Mood.Proud
        for (side in listOf(-1f, 1f)) {
            val ax = cx + side * bodyW * 0.47f
            val ang = if (armUp) -side * 60f else if (side > 0) -40f + wave else 30f
            rotate(ang, pivot = Offset(ax, armY)) {
                drawOval(top, Offset(ax - s * 0.045f, armY - s * 0.03f), Size(s * 0.09f, s * 0.14f))
                drawOval(Ink, Offset(ax - s * 0.045f, armY - s * 0.03f), Size(s * 0.09f, s * 0.14f), style = Stroke(ink * 0.8f))
            }
        }

        // face
        val eyeY = bodyTop + bodyH * 0.45f
        val eyeDx = bodyW * 0.19f
        val blinkK = if (blink > 0.96f) 0.1f else 1f
        when (mood) {
            Mood.Happy, Mood.Sad -> for (side in listOf(-1f, 1f)) {
                val e = Offset(cx + side * eyeDx, eyeY)
                drawOval(Ink, Offset(e.x - s * 0.055f, e.y - s * 0.065f * blinkK), Size(s * 0.11f, s * 0.13f * blinkK))
                if (blinkK > 0.5f) {
                    drawCircle(Color.White, s * 0.022f, Offset(e.x + s * 0.016f, e.y - s * 0.028f))
                    drawCircle(Color.White, s * 0.01f, Offset(e.x - s * 0.02f, e.y + s * 0.02f))
                }
            }
            Mood.Dizzy -> for (side in listOf(-1f, 1f)) {
                val c = Offset(cx + side * eyeDx, eyeY)
                rotate(phase * 57.3f * side, pivot = c) {
                    val p = Path()
                    var first = true
                    var a = 0f
                    while (a < 4 * PI) {
                        val r = s * 0.006f + a * s * 0.0042f
                        val x = c.x + cos(a) * r; val y = c.y + sin(a) * r
                        if (first) { p.moveTo(x, y); first = false } else p.lineTo(x, y)
                        a += 0.25f
                    }
                    drawPath(p, Ink, style = Stroke(ink * 0.6f, cap = StrokeCap.Round))
                }
            }
            Mood.Proud -> for (side in listOf(-1f, 1f)) {
                val c = Offset(cx + side * eyeDx, eyeY + s * 0.01f)
                drawArc(Ink, 200f, 140f, false, Offset(c.x - s * 0.05f, c.y - s * 0.03f), Size(s * 0.1f, s * 0.08f), style = Stroke(ink * 0.9f, cap = StrokeCap.Round))
            }
        }
        // cheeks
        val cheek = Color(0xFFFF8FA3).copy(alpha = if (rot > 0.5f) 0.15f else 0.55f)
        drawOval(cheek, Offset(cx - eyeDx - s * 0.11f, eyeY + s * 0.045f), Size(s * 0.09f, s * 0.045f))
        drawOval(cheek, Offset(cx + eyeDx + s * 0.02f, eyeY + s * 0.045f), Size(s * 0.09f, s * 0.045f))
        // mouth
        val my = eyeY + s * 0.085f
        when (mood) {
            Mood.Happy -> {
                val m = Path().apply { moveTo(cx - s * 0.04f, my); quadraticTo(cx, my + s * 0.07f, cx + s * 0.04f, my); close() }
                drawPath(m, Ink); drawOval(Color(0xFFFF7A8A), Offset(cx - s * 0.02f, my + s * 0.022f), Size(s * 0.04f, s * 0.02f))
            }
            Mood.Proud -> {
                val m = Path().apply { moveTo(cx - s * 0.07f, my - s * 0.01f); quadraticTo(cx, my + s * 0.1f, cx + s * 0.07f, my - s * 0.01f); close() }
                drawPath(m, Ink); drawOval(Color(0xFFFF7A8A), Offset(cx - s * 0.035f, my + s * 0.03f), Size(s * 0.07f, s * 0.03f))
            }
            Mood.Dizzy -> {
                val m = Path().apply {
                    moveTo(cx - s * 0.06f, my + s * 0.02f)
                    for (i in 1..6) { val x = cx - s * 0.06f + i * s * 0.02f; lineTo(x, my + s * 0.02f + if (i % 2 == 0) 0f else -s * 0.018f) }
                }
                drawPath(m, Ink, style = Stroke(ink * 0.7f, cap = StrokeCap.Round))
                // sweat drop
                drawOval(Color(0xFF8FD3FF), Offset(cx + bodyW * 0.36f, bodyTop + bodyH * 0.1f), Size(s * 0.04f, s * 0.06f))
            }
            Mood.Sad -> drawArc(Ink, 200f, 140f, false, Offset(cx - s * 0.045f, my), Size(s * 0.09f, s * 0.06f), style = Stroke(ink * 0.7f, cap = StrokeCap.Round))
        }
    }
}
