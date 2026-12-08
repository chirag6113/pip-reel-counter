package com.pip.app.particles

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * One persistent particle field that lives across every onboarding beat.
 * Each beat gives it a new set of target points (a shape); particles spring toward
 * them with a per-particle delay so shapes "assemble" and "dissolve" organically.
 */
class Particles(val n: Int = 1800) {
    private val rnd = Random(42)
    val x = FloatArray(n); val y = FloatArray(n)
    private val vx = FloatArray(n); private val vy = FloatArray(n)
    private val tx = FloatArray(n); private val ty = FloatArray(n)
    private val sz = FloatArray(n); private val tsz = FloatArray(n)
    private val a = FloatArray(n); private val ta = FloatArray(n)
    private val r = FloatArray(n); private val g = FloatArray(n); private val b = FloatArray(n)
    private val tr = FloatArray(n); private val tg = FloatArray(n); private val tb = FloatArray(n)
    private val delay = IntArray(n)
    private val slot = IntArray(n)
    private val seed = FloatArray(n) { rnd.nextFloat() * 6.28f }
    private var frame = 0
    var swirl = 0f
    /** Slow orbit of the target shape around `center` (radians / frame); alternate dots counter-rotate. */
    var spin = 0f
    var center = Offset.Zero
    var marquee = false
    var jitter = 0.6f
    var stiffness = 0.055f
    private var initialized = false

    fun initScatter(w: Float, h: Float) {
        if (initialized) return
        for (i in 0 until n) {
            x[i] = rnd.nextFloat() * w; y[i] = rnd.nextFloat() * h
            tx[i] = x[i]; ty[i] = y[i]; a[i] = 0f; ta[i] = 0f; sz[i] = 2f; tsz[i] = 2f
            r[i] = 1f; g[i] = 0.9f; b[i] = 0.7f; tr[i] = 1f; tg[i] = 0.9f; tb[i] = 0.7f
        }
        initialized = true
    }

    /**
     * @param targets shape points; particles beyond targets.size fade out near the shape.
     * @param color colour for target index i (0..targets.size)
     * @param size dot radius for target index i
     * @param stagger max frames of random start delay
     * @param order how start delays are assigned: random, or by target index (sequential fill)
     */
    fun morph(
        targets: List<Offset>,
        color: (Int, Offset) -> Color,
        size: (Int) -> Float = { 2.2f },
        stagger: Int = 40,
        sequential: Boolean = false,
        swirlKick: Float = 0f,
        hiddenAlpha: Float = 0f,
    ) {
        val perm = (0 until n).shuffled(rnd)
        val m = targets.size
        for ((k, i) in perm.withIndex()) {
            if (k < m) {
                val p = targets[k]
                tx[i] = p.x; ty[i] = p.y; ta[i] = 1f; tsz[i] = size(k)
                val c = color(k, p); tr[i] = c.red; tg[i] = c.green; tb[i] = c.blue; ta[i] = c.alpha
                slot[i] = k
                delay[i] = if (sequential) (k.toFloat() / max(1, m) * stagger).toInt() else rnd.nextInt(max(1, stagger))
            } else {
                val p = if (m > 0) targets[rnd.nextInt(m)] else Offset(x[i], y[i])
                tx[i] = p.x + (rnd.nextFloat() - 0.5f) * 60f; ty[i] = p.y + (rnd.nextFloat() - 0.5f) * 60f
                ta[i] = hiddenAlpha; tsz[i] = 1.2f; slot[i] = -1
                delay[i] = rnd.nextInt(max(1, stagger))
            }
        }
        swirl = swirlKick
    }

    /** Recolour the particle that sits on target slot k (e.g. fill grid dots one by one). */
    fun setSlotColor(k: Int, c: Color, pulse: Float = 1.6f) {
        for (i in 0 until n) if (slot[i] == k) { tr[i] = c.red; tg[i] = c.green; tb[i] = c.blue; ta[i] = c.alpha; sz[i] *= pulse; return }
    }

    /** Explode outward from the centre (used before a re-form). */
    fun burst(c: Offset, power: Float = 18f) {
        for (i in 0 until n) {
            val dx = x[i] - c.x; val dy = y[i] - c.y
            val d = max(20f, sqrt(dx * dx + dy * dy))
            vx[i] += dx / d * power * (0.4f + rnd.nextFloat()); vy[i] += dy / d * power * (0.4f + rnd.nextFloat())
        }
    }

    fun step() {
        frame++
        val k = stiffness
        if (spin != 0f) {
            val c1 = cos(spin); val s1 = sin(spin); val c2 = cos(-spin * 0.7f); val s2 = sin(-spin * 0.7f)
            for (i in 0 until n) if (slot[i] >= 0) {
                val dx = tx[i] - center.x; val dy = ty[i] - center.y
                if (slot[i] % 2 == 0) { tx[i] = center.x + dx * c1 - dy * s1; ty[i] = center.y + dx * s1 + dy * c1 }
                else { tx[i] = center.x + dx * c2 - dy * s2; ty[i] = center.y + dx * s2 + dy * c2 }
            }
        }
        for (i in 0 until n) {
            if (delay[i] > 0) { delay[i]--; vx[i] *= 0.92f; vy[i] *= 0.92f; x[i] += vx[i]; y[i] += vy[i]; continue }
            var ax = (tx[i] - x[i]) * k
            var ay = (ty[i] - y[i]) * k
            if (swirl > 0.01f) {
                val dx = x[i] - center.x; val dy = y[i] - center.y
                ax += -dy * swirl * 0.0035f; ay += dx * swirl * 0.0035f
            }
            vx[i] = (vx[i] + ax) * 0.80f
            vy[i] = (vy[i] + ay) * 0.80f
            val wob = sin(frame * 0.035f + seed[i]) * jitter * 0.12f
            x[i] += vx[i] + wob; y[i] += vy[i] + cos(frame * 0.03f + seed[i]) * jitter * 0.12f
            a[i] += (ta[i] - a[i]) * 0.07f
            sz[i] += (tsz[i] - sz[i]) * 0.08f
            r[i] += (tr[i] - r[i]) * 0.06f; g[i] += (tg[i] - g[i]) * 0.06f; b[i] += (tb[i] - b[i]) * 0.06f
        }
        swirl *= 0.985f
    }

    fun draw(scope: DrawScope) = with(scope) {
        val phase = frame / 3
        for (i in 0 until n) {
            var al = a[i]
            if (al < 0.01f) continue
            if (marquee && slot[i] >= 0) al *= if ((slot[i] + phase) % 6 == 0) 1f else 0.45f
            al *= 0.82f + 0.18f * sin(frame * 0.05f + seed[i] * 3f)
            drawCircle(Color(r[i], g[i], b[i], al.coerceIn(0f, 1f)), sz[i], Offset(x[i], y[i]))
        }
    }
}

/** Shape generators — all return points in px. */
object Shapes {
    private val rnd = Random(7)

    fun ring(c: Offset, radii: List<Float>, counts: List<Int>): List<Offset> = buildList {
        radii.forEachIndexed { j, rad -> val cnt = counts[j]; for (i in 0 until cnt) { val t = i.toFloat() / cnt * 2 * PI.toFloat(); add(Offset(c.x + cos(t) * rad, c.y + sin(t) * rad)) } }
    }

    fun disc(c: Offset, rIn: Float, rOut: Float, count: Int): List<Offset> = List(count) {
        val rr = sqrt(rIn * rIn + rnd.nextFloat() * (rOut * rOut - rIn * rIn)); val t = rnd.nextFloat() * 2 * PI.toFloat()
        Offset(c.x + cos(t) * rr, c.y + sin(t) * rr)
    }

    fun spiral(c: Offset, count: Int, maxR: Float, turns: Float = 3f): List<Offset> = List(count) { i ->
        val f = i.toFloat() / count; val t = f * turns * 2 * PI.toFloat(); val rr = 20f + f * maxR
        Offset(c.x + cos(t) * rr + (rnd.nextFloat() - .5f) * 14f, c.y + sin(t) * rr + (rnd.nextFloat() - .5f) * 14f)
    }

    fun scatter(w: Float, h: Float, count: Int): List<Offset> = List(count) { Offset(rnd.nextFloat() * w, rnd.nextFloat() * h) }

    fun roundRect(c: Offset, w: Float, h: Float, rad: Float, count: Int): List<Offset> {
        val straightW = w - 2 * rad; val straightH = h - 2 * rad; val arc = (PI.toFloat() / 2) * rad
        val per = 2 * straightW + 2 * straightH + 4 * arc
        val x0 = c.x - w / 2; val y0 = c.y - h / 2
        return List(count) { i ->
            var d = i.toFloat() / count * per
            fun corner(cx: Float, cy: Float, a0: Float): Offset { val an = a0 + d / rad; return Offset(cx + cos(an) * rad, cy + sin(an) * rad) }
            when {
                d < straightW -> Offset(x0 + rad + d, y0)
                run { d -= straightW; d < arc } -> corner(x0 + w - rad, y0 + rad, -PI.toFloat() / 2)
                run { d -= arc; d < straightH } -> Offset(x0 + w, y0 + rad + d)
                run { d -= straightH; d < arc } -> corner(x0 + w - rad, y0 + h - rad, 0f)
                run { d -= arc; d < straightW } -> Offset(x0 + w - rad - d, y0 + h)
                run { d -= straightW; d < arc } -> corner(x0 + rad, y0 + h - rad, PI.toFloat() / 2)
                run { d -= arc; d < straightH } -> Offset(x0, y0 + h - rad - d)
                else -> { d -= straightH; corner(x0 + rad, y0 + rad, PI.toFloat()) }
            }
        }
    }

    fun grid(c: Offset, cols: Int, rows: Int, gap: Float): List<Offset> = buildList {
        val x0 = c.x - (cols - 1) * gap / 2; val y0 = c.y - (rows - 1) * gap / 2
        for (col in 0 until cols) for (row in 0 until rows) add(Offset(x0 + col * gap, y0 + row * gap))
    }

    /** Sample opaque pixels of something drawn on an android Canvas. */
    fun sample(w: Int, h: Int, step: Int, keep: Float = 1f, max: Int = 4000, draw: (android.graphics.Canvas) -> Unit): List<Offset> {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        draw(android.graphics.Canvas(bmp))
        val stride = bmp.rowBytes
        val px = ByteArray(stride * h)
        bmp.copyPixelsToBuffer(java.nio.ByteBuffer.wrap(px))
        bmp.recycle()
        val out = ArrayList<Offset>()
        var yy = 0
        while (yy < h) {
            var xx = (yy / step % 2) * step / 2
            while (xx < w) {
                if ((px[yy * stride + xx].toInt() and 0xFF) > 120 && rnd.nextFloat() < keep) out.add(Offset(xx.toFloat(), yy.toFloat()))
                xx += step
            }
            yy += step
        }
        out.shuffle(rnd)
        return if (out.size > max) out.subList(0, max) else out
    }

    fun text(w: Int, h: Int, text: String, typeface: Typeface?, sizePx: Float, cy: Float, step: Int = 7, weight: Int = 800, max: Int = 1700): List<Offset> =
        sample(w, h, step, max = max) { cv ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface; textSize = sizePx; textAlign = Paint.Align.CENTER
                fontVariationSettings = "'wght' $weight"
            }
            // first line big, following lines half size
            val lines = text.split('\n')
            var size = sizePx
            fun sizes() = lines.indices.map { if (it == 0) size else size * 0.5f }
            fun widest(): Float = lines.indices.maxOf { p.textSize = sizes()[it]; p.measureText(lines[it]) }
            while (widest() > w * 0.86f && size > 20f) size *= 0.92f
            val sz = sizes(); val gap = size * 0.08f
            var yTop = cy - (sz.sum() + gap * (lines.size - 1)) / 2
            lines.forEachIndexed { li, line ->
                p.textSize = sz[li]; val fm = p.fontMetrics
                cv.drawText(line, w / 2f, yTop + sz[li] / 2 - (fm.ascent + fm.descent) / 2, p)
                yTop += sz[li] + gap
            }
        }

    /** Side-profile head, outline dense + interior sparse. */
    fun head(w: Int, h: Int, c: Offset, scale: Float): Pair<List<Offset>, List<Offset>> {
        fun path(): android.graphics.Path = android.graphics.Path().apply {
            val ox = c.x - 105 * scale; val oy = c.y - 125 * scale
            fun X(v: Float) = ox + v * scale
            fun Y(v: Float) = oy + v * scale
            moveTo(X(70f), Y(250f)); lineTo(X(75f), Y(190f))
            cubicTo(X(38f), Y(175f), X(18f), Y(135f), X(22f), Y(98f))
            cubicTo(X(28f), Y(40f), X(80f), Y(8f), X(128f), Y(14f))
            cubicTo(X(170f), Y(20f), X(190f), Y(55f), X(187f), Y(88f))
            lineTo(X(200f), Y(124f)); cubicTo(X(203f), Y(131f), X(195f), Y(133f), X(190f), Y(134f))
            lineTo(X(192f), Y(152f)); cubicTo(X(193f), Y(162f), X(184f), Y(165f), X(178f), Y(166f))
            lineTo(X(179f), Y(178f)); cubicTo(X(174f), Y(190f), X(154f), Y(190f), X(138f), Y(188f))
            lineTo(X(135f), Y(250f))
        }
        val outline = sample(w, h, 5, max = 900) { cv ->
            cv.drawPath(path(), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f })
        }
        val fill = sample(w, h, 9, keep = 0.7f, max = 850) { cv ->
            cv.drawPath(path().apply { close() }, Paint(Paint.ANTI_ALIAS_FLAG))
        }
        return outline to fill
    }
}

fun Color.Companion.mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t
)

fun clamp01(v: Float) = min(1f, max(0f, v))
