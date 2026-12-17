package com.inkshelf.reader.ui.novel

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.data.ChapterInfo
import com.inkshelf.reader.data.NovelEntity
import com.inkshelf.reader.text.ChapterTitle
import com.inkshelf.reader.ui.common.NovelCover
import com.inkshelf.reader.ui.common.appContainer
import com.inkshelf.reader.ui.common.percent
import com.inkshelf.reader.ui.common.relativeTime
import kotlinx.coroutines.launch

@Composable
fun NovelScreen(
    novelId: Long,
    onBack: () -> Unit,
    onOpenChapter: (Long) -> Unit,
    onAddChapters: (Long) -> Unit,
    onUpdateFromFile: (Long) -> Unit,
) {
    val container = appContainer()
    val repo = container.repository
    val novel by remember(novelId) { repo.novel(novelId) }.collectAsStateWithLifecycle(initialValue = null)
    val chapters by remember(novelId) { repo.chapters(novelId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var selected by remember { mutableStateOf(setOf<Long>()) }
    var descending by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeleteChapters by remember { mutableStateOf(false) }

    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { container.importer.readBytes(uri)?.let { repo.setCover(novelId, it) } }
    }

    val readCount = chapters.count { it.isRead }
    val selecting = selected.isNotEmpty()
    val shown = if (descending) chapters.asReversed() else chapters

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    title = { Text("${selected.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Default.Close, "Clear selection") }
                    },
                    actions = {
                        IconButton(onClick = { selected = chapters.map { it.id }.toSet() }) {
                            Icon(Icons.Default.SelectAll, "Select all")
                        }
                        IconButton(onClick = {
                            val ids = selected
                            scope.launch { repo.setRead(ids, true) }
                            selected = emptySet()
                        }) { Icon(Icons.Default.DoneAll, "Mark as read") }
                        IconButton(onClick = {
                            val ids = selected
                            scope.launch { repo.setRead(ids, false) }
                            selected = emptySet()
                        }) { Icon(Icons.Default.RemoveDone, "Mark as unread") }
                        IconButton(onClick = { confirmDeleteChapters = true }) { Icon(Icons.Default.Delete, "Delete") }
                    },
                )
            } else {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    },
                    actions = {
                        IconButton(onClick = { descending = !descending }) { Icon(Icons.Default.SwapVert, "Reverse order") }
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Update from file") }, onClick = { menuOpen = false; onUpdateFromFile(novelId) })
                            DropdownMenuItem(text = { Text("Add chapters") }, onClick = { menuOpen = false; onAddChapters(novelId) })
                            DropdownMenuItem(text = { Text("Edit details") }, onClick = { menuOpen = false; editing = true })
                            DropdownMenuItem(text = { Text("Change cover") }, onClick = {
                                menuOpen = false
                                pickCover.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            })
                            DropdownMenuItem(text = { Text("Mark all as read") }, onClick = {
                                menuOpen = false
                                scope.launch { repo.setRead(chapters.map { it.id }, true) }
                            })
                            DropdownMenuItem(text = { Text("Mark all as unread") }, onClick = {
                                menuOpen = false
                                scope.launch { repo.setRead(chapters.map { it.id }, false) }
                            })
                            DropdownMenuItem(text = { Text("Delete novel") }, onClick = { menuOpen = false; confirmDelete = true })
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selecting && chapters.isNotEmpty()) {
                val started = chapters.any { it.isRead || it.progress > 0f }
                ExtendedFloatingActionButton(
                    onClick = { scope.launch { repo.resumeChapterId(novelId)?.let(onOpenChapter) } },
                    icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null) },
                    text = { Text(if (started) "Continue" else "Start reading") },
                )
            }
        },
    ) { padding ->
        val n = novel ?: return@Scaffold
        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item(key = "header") { Header(n, chapters.size, readCount) }
            item(key = "count") {
                Text(
                    "${chapters.size} chapters",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(shown, key = { it.id }) { ch ->
                ChapterRow(
                    chapter = ch,
                    isCurrent = ch.id == n.lastChapterId,
                    selected = ch.id in selected,
                    onClick = {
                        if (selecting) selected = selected.toggle(ch.id) else onOpenChapter(ch.id)
                    },
                    onLongClick = { selected = selected.toggle(ch.id) },
                )
            }
        }
    }

    if (editing) {
        novel?.let { n ->
            EditDialog(n, onDismiss = { editing = false }) { t, a, d ->
                editing = false
                scope.launch { repo.updateNovelInfo(novelId, t, a, d) }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this novel?") },
            text = { Text("All its chapters and reading progress will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { repo.deleteNovel(novelId); onBack() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    if (confirmDeleteChapters) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChapters = false },
            title = { Text("Delete ${selected.size} chapters?") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selected
                    confirmDeleteChapters = false
                    selected = emptySet()
                    scope.launch { repo.deleteChapters(ids) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteChapters = false }) { Text("Cancel") } },
        )
    }
}

private fun Set<Long>.toggle(id: Long) = if (id in this) this - id else this + id

@Composable
private fun Header(novel: NovelEntity, total: Int, read: Int) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row {
            NovelCover(novel.title, novel.coverPath, Modifier.width(110.dp).height(165.dp))
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(novel.title, style = MaterialTheme.typography.titleLarge)
                if (novel.author.isNotBlank()) {
                    Text(
                        novel.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("$read of $total chapters read", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else read.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp),
                    drawStopIndicator = {},
                )
                if (novel.lastReadAt > 0) {
                    Text(
                        "Last read ${relativeTime(novel.lastReadAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        if (novel.description.isNotBlank()) {
            var expanded by remember { mutableStateOf(false) }
            Text(
                novel.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp).combinedClickable(onClick = { expanded = !expanded }),
            )
        }
    }
}

@Composable
private fun ChapterRow(
    chapter: ChapterInfo,
    isCurrent: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    Column {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f).alpha(if (chapter.isRead && !selected) 0.5f else 1f)) {
            Text(
                ChapterTitle.of(chapter.title, chapter.number).full,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildString {
                append("${chapter.wordCount} words")
                if (!chapter.isRead && chapter.progress > 0.01f) append(" · ${percent(chapter.progress)} read")
                if (chapter.lastReadAt > 0) append(" · ${relativeTime(chapter.lastReadAt)}")
            }
            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Icon(Icons.Default.DoneAll, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
    if (!chapter.isRead && chapter.progress > 0.01f) {
        LinearProgressIndicator(
            progress = { chapter.progress },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp),
            drawStopIndicator = {},
        )
    }
    }
}

@Composable
private fun EditDialog(novel: NovelEntity, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf(novel.title) }
    var author by remember { mutableStateOf(novel.author) }
    var description by remember { mutableStateOf(novel.description) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(author, { author = it }, label = { Text("Author") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 3, maxLines = 6)
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSave(title, author, description) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
