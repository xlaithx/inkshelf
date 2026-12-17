package com.inkshelf.reader.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.text.ChapterTitle
import com.inkshelf.reader.ui.common.NovelCover
import com.inkshelf.reader.ui.common.appContainer
import com.inkshelf.reader.ui.common.percent
import com.inkshelf.reader.ui.common.relativeTime

@Composable
fun HistoryScreen(onOpenChapter: (Long) -> Unit, contentPadding: PaddingValues) {
    val container = appContainer()
    val history by remember { container.repository.history() }.collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(modifier = Modifier.padding(contentPadding), topBar = { TopAppBar(title = { Text("History") }) }) { padding ->
        if (history.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Chapters you open show up here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            items(history, key = { it.chapterId }) { h ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenChapter(h.chapterId) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NovelCover(h.novelTitle, h.coverPath, Modifier.width(48.dp).height(72.dp))
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(h.novelTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ChapterTitle.of(h.chapterTitle, h.number).full, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${percent(h.progress)} · ${relativeTime(h.lastReadAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
