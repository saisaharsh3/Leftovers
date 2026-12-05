package com.leftovers.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Soft sounds that go with the haptics: a detent's click as a dial turns, a pop when something is chosen, a short
 * chime when something is saved. Made here from sine waves rather than shipped as recordings, so the app carries no
 * audio files. Quiet, and only when the phone's ringer is on: never in silent or vibrate mode. Off in Settings.
 */
object Sounds {
    enum class Kind { TICK, SELECT, CONFIRM, REJECT, TOGGLE_ON, TOGGLE_OFF }

    /** Set from Settings. */
    @Volatile var enabled: Boolean = true

    private var pool: SoundPool? = null
    private val ids = HashMap<Kind, Int>()
    private var audio: AudioManager? = null
    private var lastTick = 0L

    /** Makes the sounds and loads them, once. */
    fun init(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        audio = app.getSystemService(AudioManager::class.java)
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        pool = p
        val dir = File(app.cacheDir, "sounds").apply { mkdirs() }
        Kind.entries.forEach { kind ->
            runCatching {
                val file = File(dir, "${kind.name.lowercase()}.wav")
                if (!file.exists()) writeWav(file, synth(kind))
                ids[kind] = p.load(file.path, 1)
            }
        }
    }

    fun play(kind: Kind) {
        if (!enabled) return
        val p = pool ?: return
        if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = ids[kind] ?: return
        // A fast flick passes many marks: no more than one click every 30 ms, so it purrs instead of buzzing.
        if (kind == Kind.TICK) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTick < 30) return
            lastTick = now
        }
        val volume = when (kind) {
            Kind.TICK -> 0.22f
            Kind.SELECT, Kind.TOGGLE_ON, Kind.TOGGLE_OFF -> 0.3f
            Kind.CONFIRM -> 0.35f
            Kind.REJECT -> 0.3f
        }
        p.play(id, volume, volume, 1, 0, 1f)
    }

    private const val RATE = 44_100

    /** The samples of each sound, from -1 to 1. */
    internal fun synth(kind: Kind): FloatArray = when (kind) {
        // A detent: a very short, bright click that dies away at once.
        Kind.TICK -> tone(0.008, { 2600.0 }, decay = 0.0012)
        // A pop: a short rise in pitch.
        Kind.SELECT -> tone(0.03, { t -> 900.0 + 9000.0 * t }, decay = 0.007)
        // Two notes a fifth apart, softly.
        Kind.CONFIRM -> tone(0.09, { 659.25 }, decay = 0.03) + tone(0.16, { 987.77 }, decay = 0.05)
        // A low step down.
        Kind.REJECT -> tone(0.14, { t -> 240.0 - 300.0 * t }, decay = 0.05)
        Kind.TOGGLE_ON -> tone(0.025, { 1150.0 }, decay = 0.006)
        Kind.TOGGLE_OFF -> tone(0.025, { 760.0 }, decay = 0.006)
    }

    /** A sine of [seconds] at [pitch] (Hz, by time), with a 1 ms rise and an exponential fall of [decay] seconds. */
    private fun tone(seconds: Double, pitch: (Double) -> Double, decay: Double): FloatArray {
        val n = (seconds * RATE).toInt()
        var phase = 0.0
        return FloatArray(n) { i ->
            val t = i.toDouble() / RATE
            phase += 2 * PI * pitch(t) / RATE
            val rise = (t / 0.001).coerceAtMost(1.0)
            (sin(phase) * rise * exp(-t / decay) * 0.9).toFloat()
        }
    }

    private fun writeWav(file: File, samples: FloatArray) {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort((it.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()) }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + data.capacity()); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(RATE); putInt(RATE * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(data.capacity())
        }
        FileOutputStream(file).use { it.write(header.array()); it.write(data.array()) }
    }
}
