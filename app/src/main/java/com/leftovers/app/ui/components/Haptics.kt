package com.leftovers.app.ui.components

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView

/**
 * Short haptics for the moments that matter, played on the motor at the strength chosen in Settings (the phone's
 * own effect where its strength can't be set), and following the phone's touch-feedback setting. Fired on the same frame as
 * the change it belongs to, and kept to real outcomes (saved, deleted, switched, chosen) so it stays meaningful.
 */
object Haptics {
    /** Set from Settings: off, the app vibrates for nothing. */
    @Volatile var enabled: Boolean = true

    /** Low (0), medium (1) or high (2), from Settings. */
    @Volatile var level: Int = 1

    /**
     * The motor's strength at [level]. All three play on the motor, so they step up evenly: the phone's own
     * effects can be stronger than a full-strength click on some phones, which made Medium feel like High.
     */
    fun strength(level: Int): Float = when (level) { 0 -> 0.45f; 2 -> 1f; else -> 0.72f }

    /** How a moment feels, for Low and High, which play it on the motor at their own strength. */
    enum class Feel { TICK, CLICK, DOUBLE, HEAVY }

    /** [kind] on the motor at the chosen strength, or the phone's own effect [type] where the motor can't be set. */
    fun feel(view: View, type: Int, kind: Feel = feelOf(type)) {
        if (!enabled) return
        if (!motor(view, kind, strength(level))) view.performHapticFeedback(type)
    }

    private fun feelOf(type: Int): Feel = when (type) {
        HapticFeedbackConstants.LONG_PRESS -> Feel.HEAVY
        HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.KEYBOARD_TAP -> Feel.TICK
        else -> if (Build.VERSION.SDK_INT >= 30 && type == HapticFeedbackConstants.REJECT) Feel.HEAVY else Feel.CLICK
    }

    /** Plays [kind] at [scale] (0 to 1) on the motor. False when the phone can't, so its own effect is used. */
    private fun motor(view: View, kind: Feel, scale: Float, plain: Boolean = false): Boolean {
        val vibrator = view.context.getSystemService(Vibrator::class.java) ?: return false
        if (!vibrator.hasVibrator()) return false
        val effect = runCatching {
            composed(vibrator, kind, scale) ?: oneShot(vibrator, kind, scale)
                // [plain]: a short pulse even where the motor's strength can't be set.
                ?: if (plain) VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE) else null
        }.getOrNull() ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
            }
            true
        }.getOrDefault(false)
    }

    // The crisp, designed primitives, where the phone has them (Android 11 and up, on most newer phones).
    private fun composed(vibrator: Vibrator, kind: Feel, scale: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < 30) return null
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val heavy = if (Build.VERSION.SDK_INT >= 31) VibrationEffect.Composition.PRIMITIVE_THUD else click
        val used = when (kind) { Feel.TICK -> intArrayOf(tick); Feel.HEAVY -> intArrayOf(heavy); else -> intArrayOf(click) }
        if (!vibrator.areAllPrimitivesSupported(*used)) return null
        return VibrationEffect.startComposition().apply {
            when (kind) {
                Feel.TICK -> addPrimitive(tick, scale)
                Feel.CLICK -> addPrimitive(click, scale)
                Feel.DOUBLE -> { addPrimitive(click, scale * 0.7f); addPrimitive(click, scale, 70) }
                Feel.HEAVY -> addPrimitive(heavy, scale)
            }
        }.compose()
    }

    // Otherwise a short pulse, its strength set where the motor allows it.
    private fun oneShot(vibrator: Vibrator, kind: Feel, scale: Float): VibrationEffect? {
        if (!vibrator.hasAmplitudeControl()) return null
        val amplitude = (255 * scale).toInt().coerceIn(1, 255)
        return when (kind) {
            // Long enough to be felt at Low: a motor barely starts in under 10 ms at a weak amplitude.
            Feel.TICK -> VibrationEffect.createOneShot(10, amplitude)
            Feel.CLICK -> VibrationEffect.createOneShot(16, amplitude)
            Feel.HEAVY -> VibrationEffect.createOneShot(30, amplitude)
            Feel.DOUBLE -> VibrationEffect.createWaveform(longArrayOf(0, 12, 60, 16), intArrayOf(0, (amplitude * 0.7f).toInt().coerceAtLeast(1), 0, amplitude), -1)
        }
    }

    /** Something was done: an entry saved or deleted, money paid back. */
    fun confirm(view: View) {
        Sounds.play(Sounds.Kind.CONFIRM)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK, Feel.DOUBLE)
    }

    /** Something couldn't be done. */
    fun reject(view: View) {
        Sounds.play(Sounds.Kind.REJECT)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS, Feel.HEAVY)
    }

    /** A switch turned on or off. */
    fun toggle(view: View, on: Boolean) {
        Sounds.play(if (on) Sounds.Kind.TOGGLE_ON else Sounds.Kind.TOGGLE_OFF)
        feel(view, 
            if (Build.VERSION.SDK_INT >= 34) (if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF)
            else HapticFeedbackConstants.CLOCK_TICK,
            Feel.CLICK,
        )
    }

    /** A choice among options: a segment, a chip. */
    fun select(view: View) {
        Sounds.play(Sounds.Kind.SELECT)
        feel(view, if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK, Feel.CLICK)
    }

    @Volatile private var lastDetent = 0L

    /**
     * A mark passed on a dial or wheel: a light tick on the motor at every level, with a detent's click. Not the
     * phone's own tick effect, which many phones play faintly or not at all, leaving a dial that turns without a feel.
     * A fast flick passes many marks: at most one every 25 ms, so they don't run together into a buzz.
     */
    fun detent(view: View) {
        Sounds.play(Sounds.Kind.TICK)
        if (!enabled) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastDetent < 25) return
        lastDetent = now
        if (!motor(view, Feel.TICK, strength(level), plain = true)) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** A small step, like Undo. */
    fun tick(view: View) {
        Sounds.play(Sounds.Kind.STEP)
        feel(view, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Something deleted: a soft drop away rather than the save's chime. */
    fun delete(view: View) {
        Sounds.play(Sounds.Kind.DELETE)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK, Feel.HEAVY)
    }
}

/** [onChange] for a switch, with the switch's own click felt as it flips. */
@Composable
fun toggleHaptic(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val view = LocalView.current
    return { on ->
        Haptics.toggle(view, on)
        onChange(on)
    }
}
