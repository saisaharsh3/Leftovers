package com.leftovers.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.leftovers.app.R

/**
 * Soft, short sounds under the touch: a light tap for every button, a detent's click as a dial or wheel turns, a
 * glassy pop when something is chosen, a switch's clack, a warm chime when something is
 * saved. Recorded sounds by Kenney (kenney.nl, CC0, public domain), softened and trimmed for the app. Quiet, and only
 * when the phone's ringer is on: never in silent or vibrate mode. Off in Settings.
 */
object Sounds {
    enum class Kind(val res: Int, val volume: Float) {
        TICK(R.raw.sound_tick, 0.30f),
        TAP(R.raw.sound_tap, 0.22f),
        KEY(R.raw.sound_key, 0.30f),
        SELECT(R.raw.sound_select, 0.30f),
        TOGGLE_ON(R.raw.sound_toggle_on, 0.55f),
        TOGGLE_OFF(R.raw.sound_toggle_off, 0.50f),
        CONFIRM(R.raw.sound_confirm, 0.35f),
        REJECT(R.raw.sound_reject, 0.35f),
        STEP(R.raw.sound_step, 0.28f),
        DELETE(R.raw.sound_delete, 0.32f),
    }

    /** Set from Settings. */
    @Volatile var enabled: Boolean = true

    /** Quiet (0), normal (1) or loud (2), from Settings. */
    @Volatile var level: Int = 1

    private var pool: SoundPool? = null
    private val ids = HashMap<Kind, Int>()
    private var audio: AudioManager? = null
    private val main = Handler(Looper.getMainLooper())
    private var lastTick = 0L
    @Volatile private var lastOther = 0L
    @Volatile private var hushed = 0L

    /** Loads the sounds, once. */
    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        audio = app.getSystemService(AudioManager::class.java)
        val p = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        pool = p
        Kind.entries.forEach { kind -> runCatching { ids[kind] = p.load(app, kind.res, 1) } }
    }

    fun play(kind: Kind) {
        if (!enabled) return
        val p = pool ?: return
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = ids[kind] ?: return
        val now = SystemClock.uptimeMillis()
        // A fast flick passes many marks: no more than one click every 30 ms, so it purrs instead of buzzing.
        if (kind == Kind.TICK) {
            if (now - lastTick < 30) return
            lastTick = now
        } else {
            lastOther = now
        }
        p.play(id, volumeFor(kind, level), volumeFor(kind, level), 1, 0, 1f)
    }

    /**
     * How loud [kind] plays at [level]: Quiet is about a third of Normal (10 dB down), Loud about three times
     * (10 dB up, never past full). Far enough apart to hear the difference, with each sound keeping its place
     * against the others, so a tap stays softer than a save's chime at every level.
     */
    fun volumeFor(kind: Kind, level: Int): Float =
        (kind.volume * when (level) { 0 -> 0.32f; 2 -> 3.2f; else -> 1f }).coerceIn(0f, 1f)

    /**
     * A button's tap. It waits a moment and stays quiet if the press made its own sound (a choice, a switch, a save),
     * so each touch is heard once, as what it did, or if it opened or closed a sheet or pop-up, which make none.
     */
    fun tap() {
        if (!enabled) return
        val at = SystemClock.uptimeMillis()
        main.postDelayed({ if (lastOther < at && hushed < at) play(Kind.TAP) }, 45)
    }

    /** A sheet or pop-up opened or closed: the tap that did it stays silent. */
    fun hush() {
        hushed = SystemClock.uptimeMillis()
    }
}
