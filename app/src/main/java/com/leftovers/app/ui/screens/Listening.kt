package com.leftovers.app.ui.screens

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors

/** Whether the app can listen itself (#98), with no pop-up from the phone's speech app. */
fun canListenHere(context: android.content.Context): Boolean =
    SpeechRecognizer.isRecognitionAvailable(context) ||
        (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

private enum class Hearing { Starting, Listening, Nothing }

/**
 * Speak it (#98), heard by the app on its own sheet instead of the phone's speech pop-up: a ring that moves with
 * the voice, and the words as they're heard. On the phone itself when it can (Android 12 and up, with the
 * language there), else through the phone's speech service. [onHeard] gets what was said; [onFallback] is for a
 * phone where that can't work, to use the pop-up after all.
 */
@Composable
fun ListeningSheet(onHeard: (String) -> Unit, onFallback: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val heard by rememberUpdatedState(onHeard)
    val fallback by rememberUpdatedState(onFallback)
    var state by remember { mutableStateOf(Hearing.Starting) }
    var words by remember { mutableStateOf("") }
    var level by remember { mutableFloatStateOf(0f) }
    var attempt by remember { mutableIntStateOf(0) }
    // On the phone first; its language may not be there, and then once more through the speech service.
    var throughService by remember { mutableStateOf(Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(attempt) {
        val onDevice = !throughService && Build.VERSION.SDK_INT >= 31
        val r = runCatching {
            if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        }.getOrNull()
        if (r == null) {
            fallback()
            return@DisposableEffect onDispose {}
        }
        var done = false
        fun first(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { state = Hearing.Listening }
            override fun onBeginningOfSpeech() {}
            // About −2 dB in a quiet room to 10 when speaking up.
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { level = 0f }
            override fun onPartialResults(partialResults: Bundle?) { first(partialResults)?.let { words = it } }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                if (done) return
                done = true
                val said = first(results) ?: words.takeIf { it.isNotBlank() }
                if (said != null) heard(said) else state = Hearing.Nothing
            }
            override fun onError(error: Int) {
                if (done) return
                done = true
                level = 0f
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        if (words.isNotBlank()) heard(words) else state = Hearing.Nothing
                    // Not on the phone (no model for the language, or it can't say): through the speech service.
                    12, 13, 14, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER, 11 ->
                        if (onDevice) { throughService = true; attempt++ } else fallback()
                    else -> fallback()
                }
            }
        })
        val ask = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        recognizer = r
        runCatching { r.startListening(ask) }.onFailure { fallback() }
        onDispose {
            done = true
            r.destroy()
            if (recognizer === r) recognizer = null
        }
    }

    GlassSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                when (state) {
                    Hearing.Starting -> "Getting ready…"
                    Hearing.Listening -> "Listening"
                    Hearing.Nothing -> "Didn't catch that"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = c.textPrimary,
            )
            VoiceRing(level, listening = state == Hearing.Listening)
            Text(
                words.ifBlank { if (state == Hearing.Nothing) "Try once more, a little closer." else "Say it, like \u201c250 coffee yesterday\u201d" },
                style = if (words.isBlank()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge,
                color = if (words.isBlank()) c.textSecondary else c.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Cancel", onDismiss, Modifier.weight(1f))
                if (state == Hearing.Nothing) {
                    PrimaryButton("Try again", {
                        words = ""
                        state = Hearing.Starting
                        attempt++
                    }, Modifier.weight(1f), icon = Lucide.Mic)
                } else {
                    // Done stops listening; what was heard so far comes back as the result.
                    PrimaryButton("Done", { recognizer?.stopListening() }, Modifier.weight(1f), icon = Lucide.Check, enabled = state == Hearing.Listening)
                }
            }
        }
    }
}

/** The mic in a ring that swells with the voice, and a slow ripple out from it while it listens. */
@Composable
private fun VoiceRing(level: Float, listening: Boolean) {
    val c = LocalAppColors.current
    val swell by animateFloatAsState(if (listening) level else 0f, spring(dampingRatio = 0.6f, stiffness = 260f), label = "swell")
    val ripple = rememberInfiniteTransition(label = "ripple")
    val wave by ripple.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "wave")
    val shown by animateFloatAsState(if (listening) 1f else 0.35f, tween(300), label = "shown")
    Box(
        Modifier.size(168.dp).drawBehind {
            val core = 36.dp.toPx()
            val centre = Offset(size.width / 2, size.height / 2)
            // The ripple: out from the mic to the edge, fading as it goes.
            if (listening) {
                drawCircle(c.accent.copy(alpha = 0.28f * (1 - wave)), radius = core + (size.minDimension / 2 - core) * wave, center = centre, style = Stroke(2.dp.toPx()))
            }
            // The voice: a soft disc that grows when it's loud.
            drawCircle(c.accent.copy(alpha = 0.16f * shown), radius = core + 14.dp.toPx() + 34.dp.toPx() * swell, center = centre)
            drawCircle(c.accent.copy(alpha = 0.22f * shown), radius = core + 6.dp.toPx() + 16.dp.toPx() * swell, center = centre)
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(72.dp).background(c.accent.copy(alpha = 0.4f + 0.6f * shown), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Lucide.Mic, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(30.dp))
        }
    }
}
