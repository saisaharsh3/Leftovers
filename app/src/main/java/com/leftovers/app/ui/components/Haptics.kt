package com.leftovers.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView

/**
 * Short haptics for the moments that matter, each the phone's own effect for that kind of moment, so it
 * matches the rest of the system and follows the user's touch-feedback setting. Fired on the same frame as
 * the change it belongs to, and kept to real outcomes (saved, deleted, switched, chosen) so it stays meaningful.
 */
object Haptics {
    /** Set from Settings: off, the app vibrates for nothing. */
    @Volatile var enabled: Boolean = true

    /** The phone's own effect [type], unless haptics are off in Settings. */
    fun feel(view: View, type: Int) {
        if (enabled) view.performHapticFeedback(type)
    }

    /** Something was done: an entry saved or deleted, money paid back. */
    fun confirm(view: View) {
        Sounds.play(Sounds.Kind.CONFIRM)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Something couldn't be done. */
    fun reject(view: View) {
        Sounds.play(Sounds.Kind.REJECT)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    }

    /** A switch turned on or off. */
    fun toggle(view: View, on: Boolean) {
        Sounds.play(if (on) Sounds.Kind.TOGGLE_ON else Sounds.Kind.TOGGLE_OFF)
        feel(view, 
            if (Build.VERSION.SDK_INT >= 34) (if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF)
            else HapticFeedbackConstants.CLOCK_TICK,
        )
    }

    /** A choice among options: a segment, a chip. */
    fun select(view: View) {
        Sounds.play(Sounds.Kind.SELECT)
        feel(view, if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    }

    /** A mark passed on a dial or wheel: the lightest tick, with a detent's click. */
    fun detent(view: View) {
        Sounds.play(Sounds.Kind.TICK)
        feel(view, if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    }

    /** A small step, like Undo. */
    fun tick(view: View) {
        Sounds.play(Sounds.Kind.STEP)
        feel(view, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Something deleted: a soft drop away rather than the save's chime. */
    fun delete(view: View) {
        Sounds.play(Sounds.Kind.DELETE)
        feel(view, if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK)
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
