package com.inkshelf.reader.ui.importer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inkshelf.reader.AppContainer
import com.inkshelf.reader.importer.ImportPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportUiState(
    val existingNovelTitle: String? = null,
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val pasted: String = "",
    val preview: ImportPreview? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val savedNovelId: Long? = null,
)

class ImportViewModel(private val container: AppContainer, private val novelId: Long?) : ViewModel() {
    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            if (novelId != null) {
                _state.update { it.copy(existingNovelTitle = container.repository.getNovel(novelId)?.title) }
            }
            val shared = container.pendingShare.value
            if (shared != null) {
                container.pendingShare.value = null
                if (shared.uris.isNotEmpty()) readFiles(shared.uris)
                else if (!shared.text.isNullOrBlank()) {
                    _state.update { it.copy(pasted = shared.text) }
                    parsePasted()
                }
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v) }
    fun setAuthor(v: String) = _state.update { it.copy(author = v) }
    fun setPasted(v: String) = _state.update { it.copy(pasted = v) }

    fun readFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            try {
                val preview = container.importer.readFiles(uris)
                applyPreview(preview)
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Couldn't read those files: ${e.message ?: e.javaClass.simpleName}") }
            }
        }
    }

    fun parsePasted() {
        val text = _state.value.pasted
        if (text.isBlank()) return
        applyPreview(container.importer.readText(text, "Chapter 1"))
    }

    private fun applyPreview(preview: ImportPreview) {
        _state.update {
            it.copy(
                busy = false,
                preview = preview,
                error = if (preview.chapters.isEmpty()) "No chapter text was found." else null,
                title = it.title.ifBlank { preview.suggestedTitle ?: "" },
                author = it.author.ifBlank { preview.suggestedAuthor ?: "" },
                description = it.description.ifBlank { preview.suggestedDescription ?: "" },
            )
        }
    }

    fun clearPreview() = _state.update { it.copy(preview = null, error = null) }

    fun save() {
        val s = _state.value
        val preview = s.preview ?: return
        if (preview.chapters.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                val id = if (novelId != null) {
                    container.repository.addChapters(novelId, preview.chapters)
                    novelId
                } else {
                    container.repository.createNovel(
                        title = s.title.ifBlank { "Untitled novel" },
                        author = s.author,
                        description = s.description,
                        chapters = preview.chapters,
                        cover = preview.cover,
                    )
                }
                _state.update { it.copy(busy = false, savedNovelId = id) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Saving failed: ${e.message}") }
            }
        }
    }
}
