package com.inkshelf.reader.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.data.LibraryNovel
import com.inkshelf.reader.ui.common.NovelCover
import com.inkshelf.reader.ui.common.appContainer
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    onOpenNovel: (Long) -> Unit,
    onOpenChapter: (Long) -> Unit,
    onAddNovel: () -> Unit,
    contentPadding: PaddingValues,
) {
    val container = appContainer()
    val novels by remember { container.repository.library() }.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search library") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text("Library")
                    }
                },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Default.Close else Icons.Default.Search, contentDescription = "Search")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddNovel,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add novel") },
            )
        },
    ) { padding ->
        val list = novels
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyLibrary(Modifier.padding(padding))
            else -> {
                val shown = if (query.isBlank()) list else list.filter {
                    it.novel.title.contains(query, ignoreCase = true) || it.novel.author.contains(query, ignoreCase = true)
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(118.dp),
                    contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(padding).fillMaxSize(),
                ) {
                    items(shown, key = { it.novel.id }) { item ->
                        LibraryItem(
                            item = item,
                            onClick = { onOpenNovel(item.novel.id) },
                            onContinue = {
                                scope.launch {
                                    container.repository.resumeChapterId(item.novel.id)?.let(onOpenChapter)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryItem(item: LibraryNovel, onClick: () -> Unit, onContinue: () -> Unit) {
    val unread = item.chapterCount - item.readCount
    Column(Modifier.clickable(onClick = onClick)) {
        Box {
            NovelCover(item.novel.title, item.novel.coverPath, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            if (unread > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(bottomEnd = 8.dp, topStart = 8.dp),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        "$unread",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            if (item.chapterCount > 0) {
                FilledIconButton(
                    onClick = onContinue,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    ),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(34.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Continue reading", Modifier.size(20.dp))
                }
            }
        }
        if (item.chapterCount > 0) {
            LinearProgressIndicator(
                progress = { item.readCount.toFloat() / item.chapterCount },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp),
                drawStopIndicator = {},
            )
        }
        Text(
            item.novel.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            "${item.readCount} / ${item.chapterCount} read",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyLibrary(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            "Your shelf is empty",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            "Add a novel from .txt, .md or .epub files, or paste a whole manuscript and it will be split into chapters.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
