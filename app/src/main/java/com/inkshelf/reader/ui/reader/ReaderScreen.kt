package com.inkshelf.reader.ui.reader

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.audio.NarratorState
import com.inkshelf.reader.data.ChapterEntity
import com.inkshelf.reader.data.ReaderTheme
import com.inkshelf.reader.data.Settings
import com.inkshelf.reader.text.BlockKind
import com.inkshelf.reader.text.ChapterTitle
import com.inkshelf.reader.ui.common.appContainer
import com.inkshelf.reader.ui.common.appViewModel
import com.inkshelf.reader.ui.common.percent
import com.inkshelf.reader.ui.theme.ReaderColors
import com.inkshelf.reader.ui.theme.colors
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    chapterId: Long,
    onBack: () -> Unit,
    /** Opens another chapter in place of this one. */
    onOpenChapter: (Long) -> Unit,
) {
    val container = appContainer()
    val vm = appViewModel { ReaderViewModel(it, chapterId) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val narration by container.narrator.state.collectAsStateWithLifecycle()
    val colors = settings.readerTheme.colors()

    val chapter = ui.chapter
    if (chapter == null) {
        Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            if (ui.missing) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("This chapter no longer exists.", color = colors.text)
                    TextButton(onClick = onBack) { Text("Go back") }
                }
            }
        }
        return
    }
    ReaderContent(
        ui = ui,
        chapter = chapter,
        settings = settings,
        colors = colors,
        narration = narration,
        onBack = onBack,
        onOpenChapter = onOpenChapter,
        onSave = vm::save,
    )
}

@Composable
private fun ReaderContent(
    ui: ReaderUiState,
    chapter: ChapterEntity,
    settings: Settings,
    colors: ReaderColors,
    narration: NarratorState,
    onBack: () -> Unit,
    onOpenChapter: (Long) -> Unit,
    onSave: (Float, Int, Int) -> Unit,
) {
    val container = appContainer()
    val narrator = container.narrator
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState(chapter.scrollIndex, chapter.scrollOffset)
    var chrome by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val blocks = ui.blocks
    val narratingThis = narration.chapterId == chapter.id
    val listening = narratingThis && narration.playing

    val progress by remember { derivedStateOf { readProgress(listState) } }

    // Save the position a moment after scrolling stops, and once more when leaving.
    val latestSave by rememberUpdatedState(onSave)
    LaunchedEffect(listState) {
        snapshotFlow { Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, progress) }
            .debounce(700)
            .collect { (index, offset, p) -> latestSave(p, index, offset) }
    }
    DisposableEffect(Unit) {
        onDispose { onSave(readProgress(listState), listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
    }

    SystemBars(visible = chrome, lightPage = settings.readerTheme == ReaderTheme.Light || settings.readerTheme == ReaderTheme.Sepia)
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // While listening, keep the spoken paragraph on screen.
    LaunchedEffect(narration.paragraph, listening) {
        if (!listening) return@LaunchedEffect
        val item = narration.paragraph + 1
        val visible = listState.layoutInfo.visibleItemsInfo
        val first = visible.firstOrNull()?.index ?: 0
        val last = visible.lastOrNull()?.index ?: 0
        if (item < first || item >= last) listState.animateScrollToItem(item, -120)
    }

    // When the narrator moves on to the next chapter, follow it.
    var following by remember { mutableStateOf(false) }
    LaunchedEffect(listening) { if (listening) following = true }
    LaunchedEffect(narration.chapterId) {
        val id = narration.chapterId
        if (following && id != null && id != chapter.id && narration.playing) onOpenChapter(id)
    }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun listenFrom(paragraph: Int) {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        following = true
        narrator.play(chapter.id, paragraph.coerceAtLeast(0))
    }

    val statusPad = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val navPad = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val textStyle = TextStyle(
        color = colors.text,
        fontSize = settings.fontSize.sp,
        lineHeight = settings.lineHeight.em,
        fontFamily = if (settings.serif) FontFamily.Serif else FontFamily.SansSerif,
    )
    val toggleChrome = { chrome = !chrome }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = statusPad + 28.dp, bottom = navPad + 120.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "title") {
                Column(
                    Modifier.fillMaxWidth()
                        .combinedClickable(interactionSource = null, indication = null, onClick = toggleChrome)
                        .padding(bottom = 28.dp),
                ) {
                    val heading = ChapterTitle.of(chapter.title, chapter.number)
                    Text(
                        heading.label,
                        color = colors.muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        heading.name ?: heading.label,
                        style = textStyle.copy(fontSize = (settings.fontSize * 1.45f).sp, lineHeight = 1.25.em, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            itemsIndexed(blocks) { index, block ->
                val highlighted = narratingThis && narration.paragraph == index
                val modifier = Modifier
                    .fillMaxWidth()
                    .background(if (highlighted) colors.highlight else Color.Transparent, RoundedCornerShape(6.dp))
                    .combinedClickable(
                        interactionSource = null,
                        indication = null,
                        onClick = toggleChrome,
                        onLongClickLabel = "Listen from here",
                        onLongClick = { listenFrom(index) },
                    )
                when (block.kind) {
                    BlockKind.SceneBreak -> Text(
                        "⁂",
                        style = textStyle.copy(color = colors.muted, textAlign = TextAlign.Center),
                        modifier = modifier.padding(vertical = 18.dp),
                    )
                    BlockKind.Heading -> Text(
                        block.text,
                        style = textStyle.copy(fontWeight = FontWeight.Bold, fontSize = (settings.fontSize * 1.1f).sp),
                        modifier = modifier.padding(top = 18.dp, bottom = 10.dp),
                    )
                    BlockKind.Text -> Text(
                        block.text,
                        style = textStyle,
                        modifier = modifier.padding(bottom = (settings.fontSize * 0.85f).dp),
                    )
                }
            }
            item(key = "end") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("End of chapter ${chapter.number}", color = colors.muted, style = MaterialTheme.typography.labelLarge)
                    val next = ui.nextId
                    if (next != null) {
                        Button(onClick = { onSave(1f, listState.firstVisibleItemIndex, 0); onOpenChapter(next) }) {
                            Text("Next chapter")
                        }
                    } else {
                        Text("You're all caught up.", color = colors.text)
                        OutlinedButton(onClick = onBack) { Text("Back to novel") }
                    }
                }
            }
        }

        // A quiet progress line that is always there, like a page footer.
        if (!chrome && !narratingThis) {
            Text(
                "${chapter.number} / ${ui.chapterCount}  ·  ${percent(progress)}",
                color = colors.muted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 6.dp),
            )
        }

        AnimatedVisibility(
            visible = chrome,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f), tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    Column(Modifier.weight(1f)) {
                        Text(ChapterTitle.of(chapter.title, chapter.number).full, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ui.novelTitle, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { listenFrom((listState.firstVisibleItemIndex - 1).coerceAtLeast(0)) }) {
                        Icon(Icons.Default.Headphones, "Listen")
                    }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Tune, "Reader settings") }
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter)) {
            AnimatedVisibility(
                visible = chrome,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f), tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = ui.previousId != null, onClick = { ui.previousId?.let(onOpenChapter) }) {
                                Icon(Icons.AutoMirrored.Filled.NavigateBefore, "Previous chapter")
                            }
                            Slider(
                                value = progress,
                                onValueChange = { v ->
                                    val target = (v * (listState.layoutInfo.totalItemsCount - 1)).toInt()
                                    scope.launch { listState.scrollToItem(target.coerceAtLeast(0)) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(enabled = ui.nextId != null, onClick = { ui.nextId?.let(onOpenChapter) }) {
                                Icon(Icons.AutoMirrored.Filled.NavigateNext, "Next chapter")
                            }
                        }
                        Text(
                            "Chapter ${chapter.number} of ${ui.chapterCount} · ${percent(progress)} · ${chapter.wordCount} words",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
            if (narratingThis) {
                PlayerBar(
                    narration = narration,
                    speed = settings.speechRate,
                    onToggle = { narrator.toggle() },
                    onBack = { narrator.skip(-1) },
                    onForward = { narrator.skip(1) },
                    onStop = { narrator.stop() },
                    onSpeed = {
                        val steps = listOf(0.8f, 1f, 1.2f, 1.4f, 1.6f, 1.8f, 2f)
                        val next = steps.firstOrNull { it > settings.speechRate + 0.01f } ?: steps.first()
                        container.appScope.launch { container.settings.setSpeechRate(next) }
                    },
                )
            }
        }

        // A thin bar along the very bottom edge showing how far through the chapter you are.
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            trackColor = Color.Transparent,
            drawStopIndicator = {},
        )
    }

    if (showSettings) {
        ReaderSettingsSheet(settings = settings, onDismiss = { showSettings = false })
    }
}

@Composable
private fun PlayerBar(
    narration: NarratorState,
    speed: Float,
    onToggle: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onStop: () -> Unit,
    onSpeed: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (narration.error != null) {
                Text(narration.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            LinearProgressIndicator(
                progress = {
                    if (narration.paragraphCount == 0) 0f else narration.paragraph.toFloat() / narration.paragraphCount
                },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                drawStopIndicator = {},
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                TextButton(onClick = onSpeed) { Text("${"%.1f".format(speed)}×") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onBack) { Icon(Icons.Default.FastRewind, "Previous paragraph") }
                FilledIconButton(onClick = onToggle, modifier = Modifier.padding(horizontal = 8.dp)) {
                    if (narration.loading) {
                        CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(if (narration.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (narration.playing) "Pause" else "Play")
                    }
                }
                IconButton(onClick = onForward) { Icon(Icons.Default.FastForward, "Next paragraph") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onStop) { Icon(Icons.Default.Close, "Stop listening") }
            }
        }
    }
}

private fun readProgress(state: LazyListState): Float {
    val info = state.layoutInfo
    val total = info.totalItemsCount
    if (total <= 1) return 0f
    val visible = info.visibleItemsInfo
    val last = visible.lastOrNull()
    if (last != null && last.index == total - 1 && last.offset + last.size <= info.viewportEndOffset) return 1f
    val first = visible.firstOrNull() ?: return 0f
    val fraction = if (first.size > 0) (-first.offset).toFloat() / first.size else 0f
    return ((first.index + fraction.coerceIn(0f, 1f)) / (total - 1)).coerceIn(0f, 1f)
}

@Composable
private fun SystemBars(visible: Boolean, lightPage: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val original = remember(controller) { controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars }
    DisposableEffect(Unit) {
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = original.first
            controller.isAppearanceLightNavigationBars = original.second
        }
    }
    DisposableEffect(visible, lightPage) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = lightPage && !visible
        controller.isAppearanceLightNavigationBars = lightPage && !visible
        if (visible) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {}
    }
}
