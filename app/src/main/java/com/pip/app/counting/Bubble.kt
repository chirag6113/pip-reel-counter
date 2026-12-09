package com.pip.app.counting

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.pip.app.R
import com.pip.app.pip.Mood
import com.pip.app.pip.drawPip
import kotlin.math.abs
import kotlin.math.roundToInt

/** The little "Pip + 12/40" pill drawn over reel apps. Plain View so it works inside a service window. */
@SuppressLint("ViewConstructor")
class BubbleView(ctx: Context, private val onMoved: (x: Int, y: Int) -> Unit, private val onTap: () -> Unit) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val face = ResourcesCompat.getFont(ctx, R.font.bricolage)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF015120F.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 17 * d; fontVariationSettings = "'wght' 800" }
    private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 12 * d; color = 0xFF6F665B.toInt(); fontVariationSettings = "'wght' 600" }
    private val pipScope = CanvasDrawScope()
    private var count = 0
    private var limit = 40
    private var popScale = 1f
    private var phase = 0f
    private val idle = ValueAnimator.ofFloat(0f, 6.283f).apply {
        duration = 2600; repeatCount = ValueAnimator.INFINITE
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }

    fun update(count: Int, limit: Int, pop: Boolean) {
        val changed = count != this.count || limit != this.limit
        this.count = count; this.limit = limit
        if (changed) requestLayout()
        if (pop) ValueAnimator.ofFloat(1.25f, 1f).apply {
            duration = 450; interpolator = OvershootInterpolator(3f)
            addUpdateListener { popScale = it.animatedValue as Float; invalidate() }
        }.start()
        invalidate()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); idle.start() }
    override fun onDetachedFromWindow() { idle.cancel(); super.onDetachedFromWindow() }

    private fun label() = "$count/$limit"
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (8 * d + 38 * d + 8 * d + txt.measureText(label()) + 14 * d).roundToInt()
        setMeasuredDimension(w, (54 * d).roundToInt())
    }

    override fun onDraw(c: Canvas) {
        val ratio = count / limit.toFloat().coerceAtLeast(1f)
        val accent = when { ratio >= 1f -> 0xFFFF5A5F.toInt(); ratio >= 0.8f -> 0xFFFF8A65.toInt(); else -> 0xFFFFB45E.toInt() }
        c.save()
        c.scale(popScale, popScale, width / 2f, height / 2f)
        val r = RectF(1.5f * d, 4 * d, width - 1.5f * d, height - 4 * d)
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, bg)
        stroke.color = accent
        c.drawRoundRect(r, r.height() / 2, r.height() / 2, stroke)
        // Pip on the left
        val ps = 38 * d
        c.save(); c.translate(8 * d, (height - ps) / 2f)
        pipScope.draw(Density(d), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(c), Size(ps, ps)) {
            drawPip(if (ratio >= 1f) Mood.Dizzy else Mood.Happy, ((ratio - 0.5f) * 1.4f).coerceIn(0f, 1f), phase, 0f, 0f)
        }
        c.restore()
        txt.color = accent
        val tx = 8 * d + ps + 8 * d
        val base = height / 2f - (txt.ascent() + txt.descent()) / 2 - 3 * d
        c.drawText("$count", tx, base, txt)
        c.drawText("/$limit", tx + txt.measureText("$count"), base, sub.apply { textSize = 13 * d })
        c.restore()
    }

    // --- drag to move, tap passes through to onTap ---------------------------------------
    private var downX = 0f; private var downY = 0f; private var startX = 0; private var startY = 0; private var dragging = false
    var params: WindowManager.LayoutParams? = null
    var wm: WindowManager? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val p = params ?: return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; dragging = false }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX; val dy = e.rawY - downY
                if (!dragging && abs(dx) + abs(dy) > 12 * d) dragging = true
                if (dragging) { p.x = startX + dx.toInt(); p.y = (startY + dy.toInt()).coerceAtLeast(0); wm?.updateViewLayout(this, p) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) { onTap(); return true }
                val screenW = resources.displayMetrics.widthPixels
                val target = if (p.x + width / 2 < screenW / 2) (8 * d).toInt() else screenW - width - (8 * d).toInt()
                ValueAnimator.ofInt(p.x, target).apply {
                    duration = 260; interpolator = OvershootInterpolator(1.2f)
                    addUpdateListener { p.x = it.animatedValue as Int; if (isAttachedToWindow) wm?.updateViewLayout(this@BubbleView, p) }
                    start()
                }
                onMoved(target, p.y)
            }
        }
        return true
    }
}

/** Shows/hides the bubble from the accessibility service (TYPE_ACCESSIBILITY_OVERLAY needs no extra permission). */
class BubbleController(private val ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private var view: BubbleView? = null
    val showing: Boolean get() = view != null

    fun show(count: Int, limit: Int, pop: Boolean = false) {
        if (!ReelStore.bubbleOn) { hide(); return }
        val v = view ?: run {
            val d = ctx.resources.displayMetrics.density
            val bv = BubbleView(ctx, onMoved = { x, y -> ReelStore.bubbleX = x; ReelStore.bubbleY = y }, onTap = { view?.update(count, limit, true) })
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = ReelStore.bubbleX.takeIf { it >= 0 } ?: (12 * d).toInt()
                y = ReelStore.bubbleY.takeIf { it >= 0 } ?: (110 * d).toInt()
            }
            bv.params = p; bv.wm = wm
            bv.alpha = 0f; bv.scaleX = 0.6f; bv.scaleY = 0.6f
            wm.addView(bv, p)
            bv.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(2f)).start()
            view = bv; bv
        }
        v.update(count, limit, pop)
    }

    fun hide() {
        val v = view ?: return
        view = null
        v.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f).setDuration(180).withEndAction { runCatching { wm.removeView(v) } }.start()
    }
}
