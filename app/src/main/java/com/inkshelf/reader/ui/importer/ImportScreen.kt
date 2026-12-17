package com.inkshelf.reader.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.data.SyncStatus
import com.inkshelf.reader.ui.common.appViewModel

@Composable
fun ImportScreen(novelId: Long?, update: Boolean, onBack: () -> Unit, onDone: (Long) -> Unit) {
    val vm = appViewModel { ImportViewModel(it, novelId, update) }
    val s by vm.state.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.readFiles(uris)
    }

    LaunchedEffect(s.savedNovelId) { s.savedNovelId?.let(onDone) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            s.updating -> "Update from file"
                            s.existingNovelTitle != null -> "Add chapters"
                            else -> "Add novel"
                        },
                    )
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        val preview = s.preview
        if (preview == null || preview.chapters.isEmpty()) {
            Column(
                Modifier.padding(padding).fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                s.existingNovelTitle?.let {
                    Text(
                        if (s.updating) {
                            "Pick the newest copy of $it (the whole book). New chapters are added, edited ones are " +
                                "refreshed, and your reading progress stays."
                        } else {
                            "New chapters go after the last chapter of $it."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("From files", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pick one .epub, or any number of .txt / .md files. Several files are sorted by name " +
                                "(chapter 2 before chapter 10) and each becomes a chapter. One big file is split at its chapter headings.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        FilledTonalButton(onClick = { pick.launch(arrayOf("text/*", "application/epub+zip", "application/octet-stream")) }) {
                            Icon(Icons.Default.FileOpen, null, Modifier.size(18.dp))
                            Text("  Choose files")
                        }
                    }
                }
                Card(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Paste text", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Paste a whole manuscript. Lines like \"# Chapter 3: The Ford\" or \"Chapter 3\" start new chapters.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = s.pasted,
                            onValueChange = vm::setPasted,
                            placeholder = { Text("Paste here") },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                        FilledTonalButton(enabled = s.pasted.isNotBlank(), onClick = vm::parsePasted) {
                            Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp))
                            Text("  Find chapters")
                        }
                    }
                }
                if (s.busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        } else {
            Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
                if (s.existingNovelTitle == null) {
                    OutlinedTextField(s.title, vm::setTitle, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        s.author, vm::setAuthor, label = { Text("Author") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val sync = s.sync
                    Text(
                        if (s.updating && sync != null) {
                            "${sync.added.size} new · ${sync.changed.size} updated · ${sync.unchanged} unchanged"
                        } else {
                            "Found ${preview.chapters.size} chapters · ${preview.chapters.sumOf { it.wordCount }} words"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = vm::clearPreview) { Text("Start over") }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
                    itemsIndexed(preview.chapters) { i, ch ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text("${i + 1}.", Modifier.size(width = 40.dp, height = 20.dp), style = MaterialTheme.typography.bodySmall)
                            Text(ch.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            when (s.sync?.status?.getOrNull(i)) {
                                SyncStatus.New -> Text("NEW  ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                SyncStatus.Updated -> Text("UPDATED  ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                else -> {}
                            }
                            Text("${ch.wordCount} w", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                val nothingToDo = s.updating && s.sync?.let { it.added.isEmpty() && it.changed.isEmpty() } == true
                Button(
                    enabled = !s.busy && !nothingToDo && (!s.updating || s.sync != null),
                    onClick = vm::save,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                ) {
                    Text(
                        when {
                            nothingToDo -> "Already up to date"
                            s.updating -> "Update novel"
                            s.existingNovelTitle != null -> "Add ${preview.chapters.size} chapters"
                            else -> "Add to library"
                        },
                    )
                }
            }
        }
    }
}
