package com.inkshelf.reader.audio

/** A voice the user can pick. */
data class VoiceOption(
    val id: String,
    val label: String,
    val locale: String,
    val needsNetwork: Boolean,
    val quality: Int,
)

/**
 * Something that can say a piece of text and report when it is done.
 *
 * The narrator only talks to this interface. Android's built-in TTS is the first engine;
 * a neural engine (an on-device model like Piper/Kokoro, or a cloud voice that returns
 * audio files) can be added later as another implementation without touching the reader.
 */
interface SpeechEngine {
    /** Called once the engine is ready, or with an error message if it never will be. */
    fun start(onReady: (error: String?) -> Unit)
    fun voices(): List<VoiceOption>
    fun configure(rate: Float, pitch: Float, voiceId: String?)

    /** Speaks [text]. [onDone] runs on the main thread when it finishes, unless [stop] was called first. */
    fun speak(text: String, onDone: () -> Unit)
    fun stop()
    fun shutdown()
}
