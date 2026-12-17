package com.inkshelf.reader.audio

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.first
import com.inkshelf.reader.data.ChapterEntity
import com.inkshelf.reader.data.NovelRepository
import com.inkshelf.reader.data.SettingsStore
import com.inkshelf.reader.text.TextFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NarratorState(
    val chapterId: Long? = null,
    val novelId: Long? = null,
    val novelTitle: String = "",
    val chapterTitle: String = "",
    /** Index into the chapter's blocks (see [TextFormat.parse]). */
    val paragraph: Int = 0,
    val paragraphCount: Int = 0,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

/**
 * Reads chapters aloud, one paragraph at a time, and carries on into the next chapter.
 *
 * It lives for the whole app (not one screen) so listening continues when you leave the
 * reader or turn the screen off; [NarrationService] keeps the app alive meanwhile.
 * Listening position is saved as reading position, so the two always agree.
 */
class Narrator(
    context: Context,
    private val repository: NovelRepository,
    private val settings: SettingsStore,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine: SpeechEngine = AndroidSpeechEngine(appContext)
    private var engineReady = false

    private val _state = MutableStateFlow(NarratorState())
    val state: StateFlow<NarratorState> = _state.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val voices: StateFlow<List<VoiceOption>> = _voices.asStateFlow()

    private var chapter: ChapterEntity? = null
    private var speech: List<String> = emptyList()

    init {
        scope.launch {
            settings.settings.collect { s ->
                if (engineReady) engine.configure(s.speechRate, s.speechPitch, s.voice)
            }
        }
    }

    /** Starts the TTS engine early so the voice list is ready for settings. */
    fun warmUp() = ensureEngine {}

    private fun ensureEngine(then: () -> Unit) {
        if (engineReady) {
            then()
            return
        }
        engine.start { error ->
            if (error != null) {
                _state.update { it.copy(error = error, playing = false, loading = false) }
            } else {
                engineReady = true
                _voices.value = engine.voices()
                scope.launch {
                    val s = currentSettings()
                    engine.configure(s.speechRate, s.speechPitch, s.voice)
                    then()
                }
            }
        }
    }

    private suspend fun currentSettings() = settings.settings.first()

    /** Starts reading [chapterId] at block [fromParagraph]. */
    fun play(chapterId: Long, fromParagraph: Int) {
        scope.launch {
            val ch = repository.getChapter(chapterId) ?: return@launch
            load(ch, fromParagraph)
            startPlayback()
        }
    }

    fun resume() {
        if (chapter == null) return
        startPlayback()
    }

    private suspend fun load(ch: ChapterEntity, fromParagraph: Int) {
        val novel = repository.getNovel(ch.novelId)
        chapter = ch
        speech = TextFormat.parse(ch.content).map { it.speech }
        _state.update {
            it.copy(
                chapterId = ch.id,
                novelId = ch.novelId,
                novelTitle = novel?.title ?: "",
                chapterTitle = com.inkshelf.reader.text.ChapterTitle.of(ch.title, ch.number).full,
                paragraph = fromParagraph.coerceIn(0, maxOf(0, speech.size - 1)),
                paragraphCount = speech.size,
                error = null,
            )
        }
    }

    private fun startPlayback() {
        _state.update { it.copy(playing = true, loading = !engineReady, error = null) }
        NarrationService.start(appContext)
        ensureEngine {
            _state.update { it.copy(loading = false) }
            if (_state.value.playing) speakCurrent()
        }
    }

    fun pause() {
        engine.stop()
        _state.update { it.copy(playing = false) }
        savePosition()
        NarrationService.refresh(appContext)
    }

    /** Stops listening entirely: the player bar and notification go away. */
    fun stop() {
        pause()
        chapter = null
        speech = emptyList()
        _state.value = NarratorState()
        appContext.stopService(Intent(appContext, NarrationService::class.java))
    }

    fun toggle() = if (_state.value.playing) pause() else resume()

    /** Jumps to a paragraph, keeping play/pause as it was. */
    fun seek(paragraph: Int) {
        if (speech.isEmpty()) return
        _state.update { it.copy(paragraph = paragraph.coerceIn(0, speech.lastIndex)) }
        if (_state.value.playing) speakCurrent() else savePosition()
    }

    fun skip(delta: Int) = seek(_state.value.paragraph + delta)

    private fun speakCurrent() {
        var index = _state.value.paragraph
        while (index < speech.size && speech[index].isBlank()) index++
        if (index >= speech.size) {
            finishChapter()
            return
        }
        _state.update { it.copy(paragraph = index) }
        savePosition()
        engine.speak(speech[index]) {
            if (_state.value.playing) {
                _state.update { it.copy(paragraph = index + 1) }
                speakCurrent()
            }
        }
    }

    private fun finishChapter() {
        val ch = chapter ?: return
        scope.launch {
            repository.saveProgress(ch, 1f, speech.size, 0, finished = true)
            val nextId = repository.nextChapterId(ch)
            val next = nextId?.let { repository.getChapter(it) }
            if (next == null) {
                _state.update { it.copy(playing = false, paragraph = 0) }
                NarrationService.refresh(appContext)
                return@launch
            }
            load(next, 0)
            NarrationService.refresh(appContext)
            if (_state.value.playing) speakCurrent()
        }
    }

    private fun savePosition() {
        val ch = chapter ?: return
        val p = _state.value.paragraph
        val total = speech.size.coerceAtLeast(1)
        scope.launch {
            // The reader's list has a header row first, so block p is list item p + 1.
            repository.saveProgress(ch, p.toFloat() / total, p + 1, 0, finished = false)
        }
    }

    fun refreshVoices() {
        if (engineReady) _voices.value = engine.voices()
    }
}
