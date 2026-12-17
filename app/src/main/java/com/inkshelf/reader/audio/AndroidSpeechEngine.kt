package com.inkshelf.reader.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

/** The phone's own text-to-speech engine (Google, Samsung, or whatever the user installed). */
class AndroidSpeechEngine(context: Context) : SpeechEngine {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var generation = 0
    private var pendingDone: (() -> Unit)? = null

    override fun start(onReady: (String?) -> Unit) {
        if (tts != null) {
            onReady(null)
            return
        }
        var engine: TextToSpeech? = null
        engine = TextToSpeech(appContext) { status ->
            main.post {
                if (status == TextToSpeech.SUCCESS) {
                    engine?.setOnUtteranceProgressListener(listener)
                    onReady(null)
                } else {
                    tts = null
                    onReady("Text-to-speech isn't available. Install or enable a TTS engine in Android settings.")
                }
            }
        }
        tts = engine
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            val gen = utteranceId?.substringBefore(':')?.toIntOrNull() ?: return
            val last = utteranceId.endsWith(":last")
            if (!last) return
            main.post {
                if (gen == generation) {
                    val done = pendingDone
                    pendingDone = null
                    done?.invoke()
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            onDone(utteranceId)
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            onDone(utteranceId)
        }
    }

    override fun voices(): List<VoiceOption> {
        val engine = tts ?: return emptyList()
        val voices: Set<Voice> = runCatching { engine.voices }.getOrNull() ?: return emptyList()
        val language = Locale.getDefault().language
        return voices
            .filter { it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true }
            .sortedWith(
                compareByDescending<Voice> { it.locale.language == language }
                    .thenBy { it.locale.toLanguageTag() }
                    .thenByDescending { it.quality }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenBy { it.name },
            )
            .map {
                VoiceOption(
                    id = it.name,
                    label = it.name,
                    locale = it.locale.displayName,
                    needsNetwork = it.isNetworkConnectionRequired,
                    quality = it.quality,
                )
            }
    }

    override fun configure(rate: Float, pitch: Float, voiceId: String?) {
        val engine = tts ?: return
        engine.setSpeechRate(rate)
        engine.setPitch(pitch)
        val voice = voiceId?.let { id -> runCatching { engine.voices }.getOrNull()?.firstOrNull { it.name == id } }
        if (voice != null) engine.voice = voice else engine.voice = engine.defaultVoice
    }

    override fun speak(text: String, onDone: () -> Unit) {
        val engine = tts ?: return
        generation++
        pendingDone = onDone
        val chunks = chunk(text, TextToSpeech.getMaxSpeechInputLength() - 100)
        chunks.forEachIndexed { i, piece ->
            val id = "$generation:$i" + if (i == chunks.lastIndex) ":last" else ""
            engine.speak(piece, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
    }

    override fun stop() {
        generation++
        pendingDone = null
        tts?.stop()
    }

    override fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
    }

    private fun chunk(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text)
        val out = ArrayList<String>()
        var rest = text
        while (rest.length > max) {
            val cut = rest.lastIndexOfAny(charArrayOf('.', '!', '?', ';', ','), max).takeIf { it > max / 2 }
                ?: rest.lastIndexOf(' ', max).takeIf { it > 0 } ?: max
            out += rest.substring(0, cut + 1)
            rest = rest.substring(cut + 1)
        }
        if (rest.isNotBlank()) out += rest
        return out
    }
}
