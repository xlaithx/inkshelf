package com.inkshelf.reader

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.inkshelf.reader.data.Settings
import com.inkshelf.reader.ui.history.HistoryScreen
import com.inkshelf.reader.ui.importer.ImportScreen
import com.inkshelf.reader.ui.library.LibraryScreen
import com.inkshelf.reader.ui.novel.NovelScreen
import com.inkshelf.reader.ui.reader.ReaderScreen
import com.inkshelf.reader.ui.settings.SettingsScreen
import com.inkshelf.reader.ui.theme.InkshelfTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val container get() = (application as InkshelfApp).container

    /** Bumped when something outside asks us to navigate (a share, the listening notification). */
    private val externalRequest = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
            InkshelfTheme(settings.appTheme, settings.dynamicColor) {
                Surface(Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    val request by externalRequest.collectAsStateWithLifecycle()
                    LaunchedEffect(request) {
                        request?.let {
                            nav.navigate(it) { launchSingleTop = true }
                            externalRequest.value = null
                        }
                    }
                    AppNavHost(nav)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (stream != null) {
                    container.pendingShare.value = SharedImport(uris = listOf(stream))
                } else if (!text.isNullOrBlank()) {
                    container.pendingShare.value = SharedImport(text = text)
                } else {
                    return
                }
                externalRequest.value = "import"
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (uris.isNullOrEmpty()) return
                container.pendingShare.value = SharedImport(uris = uris)
                externalRequest.value = "import"
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                container.pendingShare.value = SharedImport(uris = listOf(uri))
                externalRequest.value = "import"
            }
            ACTION_OPEN_NARRATION -> {
                container.narrator.state.value.chapterId?.let { externalRequest.value = "reader/$it" }
            }
        }
    }

    companion object {
        const val ACTION_OPEN_NARRATION = "com.inkshelf.reader.OPEN_NARRATION"
    }
}

private enum class HomeTab(val label: String, val icon: ImageVector) {
    Library("Library", Icons.AutoMirrored.Filled.LibraryBooks),
    History("History", Icons.Default.History),
    Settings("Settings", Icons.Default.Settings),
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    val openChapter: (Long) -> Unit = { nav.navigate("reader/$it") }
    NavHost(nav, startDestination = "home") {
        composable("home") {
            var tab by rememberSaveable { mutableIntStateOf(0) }
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        HomeTab.entries.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) },
                            )
                        }
                    }
                },
            ) { padding ->
                val bottomOnly = PaddingValues(bottom = padding.calculateBottomPadding())
                when (HomeTab.entries[tab]) {
                    HomeTab.Library -> LibraryScreen(
                        onOpenNovel = { nav.navigate("novel/$it") },
                        onOpenChapter = openChapter,
                        onAddNovel = { nav.navigate("import") },
                        contentPadding = bottomOnly,
                    )
                    HomeTab.History -> HistoryScreen(onOpenChapter = openChapter, contentPadding = bottomOnly)
                    HomeTab.Settings -> SettingsScreen(contentPadding = bottomOnly)
                }
            }
        }
        composable(
            "novel/{novelId}",
            arguments = listOf(navArgument("novelId") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("novelId") ?: return@composable
            NovelScreen(
                novelId = id,
                onBack = { nav.popBackStack() },
                onOpenChapter = openChapter,
                onAddChapters = { nav.navigate("import?novelId=$it") },
                onUpdateFromFile = { nav.navigate("import?novelId=$it&update=true") },
            )
        }
        composable(
            "reader/{chapterId}",
            arguments = listOf(navArgument("chapterId") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("chapterId") ?: return@composable
            ReaderScreen(
                chapterId = id,
                onBack = { nav.popBackStack() },
                onOpenChapter = { next ->
                    nav.navigate("reader/$next") {
                        popUpTo("reader/{chapterId}") { inclusive = true }
                    }
                },
            )
        }
        composable(
            "import?novelId={novelId}&update={update}",
            arguments = listOf(
                navArgument("novelId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("update") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val novelId = entry.arguments?.getLong("novelId")?.takeIf { it > 0 }
            ImportScreen(
                novelId = novelId,
                update = entry.arguments?.getBoolean("update") ?: false,
                onBack = { nav.popBackStack() },
                onDone = { id ->
                    nav.popBackStack()
                    if (novelId == null) nav.navigate("novel/$id")
                },
            )
        }
    }
}
