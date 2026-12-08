package com.pip.app.feel

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf
import com.pip.app.R

/**
 * "Feel" = sound + haptics, tuned to be gentle. Every cue is quiet, short and throttled
 * so repeated taps or count-ups never become irritating.
 */
class Feel(context: Context) {
    enum class Snd { TAP, PICK, TICK, TYPE, WHOOSH, CHIME, THUD, SUCCESS, PULSE }

    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val ids = mapOf(
        Snd.TAP to R.raw.tap, Snd.PICK to R.raw.pick, Snd.TICK to R.raw.tick, Snd.TYPE to R.raw.type,
        Snd.WHOOSH to R.raw.whoosh, Snd.CHIME to R.raw.chime, Snd.THUD to R.raw.thud,
        Snd.SUCCESS to R.raw.success, Snd.PULSE to R.raw.pulse,
    ).mapValues { pool.load(context, it.value, 1) }
    private val last = HashMap<Snd, Long>()
    private val minGap = mapOf(Snd.TICK to 55L, Snd.TYPE to 70L, Snd.PULSE to 90L)

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (context.getSystemService(VibratorManager::class.java))?.defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    private val primitives = Build.VERSION.SDK_INT >= 30 && vibrator?.areAllPrimitivesSupported(
        VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
        VibrationEffect.Composition.PRIMITIVE_CLICK
    ) == true
    private var lastBuzz = 0L

    var soundOn = true
    var hapticsOn = true

    fun play(s: Snd, vol: Float = 1f, rate: Float = 1f) {
        if (!soundOn) return
        val now = SystemClock.uptimeMillis()
        val gap = minGap[s] ?: 25L
        if (now - (last[s] ?: 0L) < gap) return
        last[s] = now
        pool.play(ids.getValue(s), vol, vol, 1, 0, rate)
    }

    private fun prim(id: Int, scale: Float, fallback: Int) {
        val v = vibrator ?: return
        if (!hapticsOn) return
        val now = SystemClock.uptimeMillis()
        if (now - lastBuzz < 35) return
        lastBuzz = now
        if (primitives && Build.VERSION.SDK_INT >= 30) {
            v.vibrate(VibrationEffect.startComposition().addPrimitive(id, scale.coerceIn(0f, 1f)).compose())
        } else {
            v.vibrate(VibrationEffect.createPredefined(fallback))
        }
    }

    /** Lightest possible tick – count-ups, typing, stepper. */
    fun tick(strength: Float = 0.35f) = prim(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, strength, VibrationEffect.EFFECT_TICK)
    /** Button / option select. */
    fun click(strength: Float = 0.6f) = prim(VibrationEffect.Composition.PRIMITIVE_CLICK, strength, VibrationEffect.EFFECT_CLICK)
    /** Emotional hit (reveal). */
    fun heavy() = prim(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, VibrationEffect.EFFECT_HEAVY_CLICK)

    /** Convenience pairs. */
    fun tap() { play(Snd.TAP, 0.8f); click(0.5f) }
    fun pick() { play(Snd.PICK, 0.7f); click(0.7f) }
    fun countTick(progress: Float) { play(Snd.TICK, 0.5f, 0.9f + progress * 0.5f); tick(0.25f + progress * 0.35f) }
    fun reveal() { play(Snd.THUD, 0.9f); heavy() }
    fun success() { play(Snd.SUCCESS, 0.8f); heavy() }

    fun release() = pool.release()
}

val LocalFeel = staticCompositionLocalOf<Feel> { error("Feel not provided") }
