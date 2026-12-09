package com.pip.app.pip

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.pip.app.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Pip's moods — each maps to a hand-finished render (GPT-Image, cut out to transparent WebP). */
enum class Mood(val body: Int, val face: Int) {
    Happy(R.drawable.pip_happy, R.drawable.pip_face),
    Proud(R.drawable.pip_cheer, R.drawable.pip_face),
    Dizzy(R.drawable.pip_dizzy, R.drawable.pip_face_dizzy),
    Sad(R.drawable.pip_sad, R.drawable.pip_face),
    Calm(R.drawable.pip_calm, R.drawable.pip_face),
    Think(R.drawable.pip_think, R.drawable.pip_face),
}

/**
 * Pip, the mascot. Image-based for a polished look, brought to life in code:
 * idle bob, breathing squash-and-stretch from the feet, a gentle sway, an optional hop (`bounce` 0..1),
 * a soft contact shadow, cross-fade between moods, and `rot` (0..1) drains colour as reels pile up.
 * `face = true` shows the head crop for small avatars.
 */
@Composable
fun Pip(modifier: Modifier = Modifier, mood: Mood = Mood.Happy, rot: Float = 0f, bounce: Float = 0f, face: Boolean = false, idle: Boolean = true) {
    val t = rememberInfiniteTransition(label = "pip")
    val ph by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "ph")
    val p = if (idle) ph else 0f
    val bob = sin(p) * 0.022f                        // fraction of size
    val breathe = 1f + sin(p * 2) * 0.018f + bounce * 0.05f
    val sway = sin(p + 0.6f) * (if (mood == Mood.Dizzy) 4.5f else 1.6f)
    val hop = bounce * 0.07f
    val filter = remember(rot) {
        if (rot < 0.02f) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f - (rot * 0.75f).coerceIn(0f, 0.75f)) })
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth, maxHeight)
        if (!face) {
            // contact shadow: shrinks when Pip rises
            Canvas(Modifier.fillMaxSize()) {
                val lift = (abs(bob) + hop) * 4f
                val w = size.minDimension * (0.46f - lift * 0.4f); val h = size.minDimension * 0.06f
                drawOval(Color.Black.copy(alpha = 0.28f - lift * 0.5f), Offset((size.width - w) / 2, size.height * 0.905f), Size(w, h))
            }
        }
        Crossfade(mood, label = "mood", modifier = Modifier.fillMaxSize()) { m ->
            Image(
                painterResource(if (face) m.face else m.body), contentDescription = "Pip",
                contentScale = ContentScale.Fit, colorFilter = filter,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    if (!face) {
                        transformOrigin = TransformOrigin(0.5f, 0.92f)
                        scaleX = 2f - breathe; scaleY = breathe
                        translationY = (bob - hop) * s.toPx()
                        rotationZ = sway
                    } else {
                        rotationZ = sway * 0.6f
                        translationY = bob * s.toPx() * 0.5f
                    }
                }
            )
        }
    }
}
