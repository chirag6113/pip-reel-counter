package com.pip.app.counting

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.pip.app.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Chat-head style counter drawn over reel apps:
 *   ┌───────┐  round Pip face inside a progress ring (amber → coral as you near the limit)
 *   │ (•ᴗ•) │  + count chip tucked under it, soft shadow, "+1" floats up on every counted reel.
 *   └─12/40─┘
 * Everything is in dp, so it looks the same on every screen density.
 */
@SuppressLint("ViewConstructor")
class BubbleView(ctx: Context, private val onMoved: (x: Int, y: Int) -> Unit, private val onTap: () -> Unit) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val face = ResourcesCompat.getFont(ctx, R.font.bricolage)

    private val avatar = 58 * d          // avatar circle diameter
    private val ring = 4 * d
    private val chipH = 22 * d
    private val pad = 8 * d              // room for the shadow

    private val faceHappy = loadFace(R.drawable.pip_face)
    private val faceDizzy = loadFace(R.drawable.pip_face_dizzy)
    private fun loadFace(id: Int): Bitmap = ResourcesCompat.getDrawable(resources, id, null)!!.toBitmap(256, 256)

    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF15120F.toInt(); setShadowLayer(8 * d, 0f, 3 * d, 0x66000000) }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A221B.toInt() }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ring; color = 0xFF3A322A.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ring; strokeCap = Paint.Cap.ROUND }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val chip = Paint(Paint.ANTI_ALIAS_FLAG).apply { setShadowLayer(4 * d, 0f, 1.5f * d, 0x55000000) }
    private val chipText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 12.5f * d; fontVariationSettings = "'wght' 800"; textAlign = Paint.Align.CENTER }
    private val plusText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 15 * d; fontVariationSettings = "'wght' 800"; textAlign = Paint.Align.CENTER; color = 0xFFFFB45E.toInt() }

    private var count = 0
    private var limit = 40
    private var pop = 1f
    private var plus = 0f          // 0..1 progress of the floating "+1"
    private var phase = 0f
    private val idle = ValueAnimator.ofFloat(0f, 6.283f).apply {
        duration = 3000; repeatCount = ValueAnimator.INFINITE
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // needed for setShadowLayer on shapes

    fun update(count: Int, limit: Int, popNow: Boolean) {
        val grew = count > this.count && this.count > 0
        this.count = count; this.limit = limit
        if (popNow || grew) {
            ValueAnimator.ofFloat(1.18f, 1f).apply { duration = 520; interpolator = OvershootInterpolator(3.2f); addUpdateListener { pop = it.animatedValue as Float; invalidate() } }.start()
            if (grew || popNow) ValueAnimator.ofFloat(0f, 1f).apply { duration = 900; interpolator = DecelerateInterpolator(); addUpdateListener { plus = it.animatedValue as Float; invalidate() } }.start()
        }
        invalidate()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); idle.start() }
    override fun onDetachedFromWindow() { idle.cancel(); super.onDetachedFromWindow() }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (avatar + pad * 2).roundToInt()
        val h = (pad + 22 * d /* room for +1 */ + avatar + chipH * 0.55f + pad).roundToInt()
        setMeasuredDimension(w, h)
    }

    private fun ratio() = count / max(1, limit).toFloat()

    override fun onDraw(c: Canvas) {
        val r = ratio()
        val accent = when { r >= 1f -> 0xFFFF5A5F.toInt(); r >= 0.8f -> 0xFFFF8A65.toInt(); else -> 0xFFFFB45E.toInt() }
        val cx = width / 2f
        val cy = pad + 22 * d + avatar / 2
        val breathe = 1f + sin(phase) * 0.012f

        c.save()
        c.scale(pop * breathe, pop * breathe, cx, cy)

        // avatar disc with shadow
        c.drawCircle(cx, cy, avatar / 2, shadow)
        c.drawCircle(cx, cy, avatar / 2 - ring / 2, disc)
        // progress ring
        val ringR = avatar / 2 - ring / 2
        val box = RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
        c.drawArc(box, 0f, 360f, false, track)
        arc.shader = SweepGradient(cx, cy, intArrayOf(0xFFFFE1A3.toInt(), accent, accent, 0xFFFFE1A3.toInt()), floatArrayOf(0f, 0.6f, 0.95f, 1f)).also {
            val m = Matrix(); m.setRotate(-90f, cx, cy); it.setLocalMatrix(m)
        }
        c.drawArc(box, -90f, 360f * r.coerceIn(0.02f, 1f), false, arc)
        // Pip face clipped to circle
        val bmp = if (r >= 1f) faceDizzy else faceHappy
        val fr = avatar / 2 - ring * 1.9f
        val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val m = Matrix(); val sc = (fr * 2.12f) / bmp.width
        m.setScale(sc, sc); m.postTranslate(cx - bmp.width * sc / 2, cy - bmp.height * sc * 0.47f)
        shader.setLocalMatrix(m); facePaint.shader = shader
        c.drawCircle(cx, cy, fr, facePaint)

        // count chip under the avatar
        val label = "$count/$limit"
        val tw = chipText.measureText(label) + 16 * d
        val chipTop = cy + avatar / 2 - chipH * 0.45f
        chip.color = accent
        c.drawRoundRect(RectF(cx - tw / 2, chipTop, cx + tw / 2, chipTop + chipH), chipH / 2, chipH / 2, chip)
        chipText.color = if (r >= 1f) Color.WHITE else 0xFF3A2208.toInt()
        c.drawText(label, cx, chipTop + chipH / 2 - (chipText.ascent() + chipText.descent()) / 2, chipText)
        c.restore()

        // floating "+1"
        if (plus in 0.01f..0.99f) {
            plusText.alpha = (255 * (1f - plus)).toInt()
            plusText.color = accent; plusText.alpha = (255 * (1f - plus)).toInt()
            c.drawText("+1", cx + avatar * 0.32f, cy - avatar / 2 - plus * 20 * d + 6 * d, plusText)
        }
    }

    // --- drag to move (snaps to nearest edge), tap = little pop ---------------------------------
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
                if (!dragging && abs(dx) + abs(dy) > 10 * d) dragging = true
                if (dragging) {
                    val dm = resources.displayMetrics
                    p.x = (startX + dx.toInt()).coerceIn(0, dm.widthPixels - width)
                    p.y = (startY + dy.toInt()).coerceIn(0, dm.heightPixels - height)
                    wm?.updateViewLayout(this, p)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) { onTap(); return true }
                val screenW = resources.displayMetrics.widthPixels
                val target = if (p.x + width / 2 < screenW / 2) 0 else screenW - width
                ValueAnimator.ofInt(p.x, target).apply {
                    duration = 280; interpolator = OvershootInterpolator(1.1f)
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
            val dm = ctx.resources.displayMetrics
            val bv = BubbleView(ctx, onMoved = { x, y -> ReelStore.bubbleX = x; ReelStore.bubbleY = y }, onTap = { view?.update(count, limit, true) })
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                // default: right edge, a third of the way down (clear of status bar and app headers)
                x = ReelStore.bubbleX.takeIf { it >= 0 }?.coerceAtMost(dm.widthPixels - (80 * dm.density).toInt()) ?: (dm.widthPixels - (78 * dm.density).toInt())
                y = ReelStore.bubbleY.takeIf { it >= 0 }?.coerceAtMost(dm.heightPixels - (120 * dm.density).toInt()) ?: (dm.heightPixels * 0.30f).toInt()
            }
            bv.params = p; bv.wm = wm
            bv.alpha = 0f; bv.scaleX = 0.5f; bv.scaleY = 0.5f
            wm.addView(bv, p)
            bv.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(2.2f)).start()
            view = bv; bv
        }
        v.update(count, limit, pop)
    }

    fun hide() {
        val v = view ?: return
        view = null
        v.animate().alpha(0f).scaleX(0.6f).scaleY(0.6f).setDuration(180).withEndAction { runCatching { wm.removeView(v) } }.start()
    }
}
