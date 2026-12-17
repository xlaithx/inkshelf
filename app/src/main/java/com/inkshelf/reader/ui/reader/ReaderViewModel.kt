package com.inkshelf.reader.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inkshelf.reader.AppContainer
import com.inkshelf.reader.data.ChapterEntity
import com.inkshelf.reader.text.Block
import com.inkshelf.reader.text.TextFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReaderUiState(
    val chapter: ChapterEntity? = null,
    val novelTitle: String = "",
    val blocks: List<Block> = emptyList(),
    val previousId: Long? = null,
    val nextId: Long? = null,
    val chapterCount: Int = 0,
    val missing: Boolean = false,
)

class ReaderViewModel(private val container: AppContainer, chapterId: Long) : ViewModel() {
    private val repo = container.repository
    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val chapter = repo.getChapter(chapterId)
            if (chapter == null) {
                _state.value = ReaderUiState(missing = true)
                return@launch
            }
            val blocks = withContext(Dispatchers.Default) { TextFormat.parse(chapter.content) }
            _state.value = ReaderUiState(
                chapter = chapter,
                novelTitle = repo.getNovel(chapter.novelId)?.title ?: "",
                blocks = blocks,
                previousId = repo.previousChapterId(chapter),
                nextId = repo.nextChapterId(chapter),
                chapterCount = repo.chapterCount(chapter.novelId),
            )
            // Opening a chapter makes it the novel's "continue" point and puts it in history.
            repo.saveProgress(chapter, chapter.progress, chapter.scrollIndex, chapter.scrollOffset, finished = false)
        }
    }

    fun save(progress: Float, index: Int, offset: Int) {
        val chapter = _state.value.chapter ?: return
        container.appScope.launch {
            repo.saveProgress(chapter, progress, index, offset, finished = progress >= 0.995f)
        }
    }
}
