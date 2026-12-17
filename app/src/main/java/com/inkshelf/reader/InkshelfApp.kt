package com.inkshelf.reader

import android.app.Application
import android.content.Context
import android.net.Uri
import com.inkshelf.reader.audio.Narrator
import com.inkshelf.reader.data.AppDatabase
import com.inkshelf.reader.data.NovelRepository
import com.inkshelf.reader.data.SettingsStore
import com.inkshelf.reader.importer.Importer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** Text or files shared into the app, waiting for the import screen. */
data class SharedImport(val text: String? = null, val uris: List<Uri> = emptyList())

class AppContainer(context: Context) {
    val database = AppDatabase.build(context)
    val repository = NovelRepository(context, database)
    val settings = SettingsStore(context)
    val importer = Importer(context.contentResolver)
    val narrator by lazy { Narrator(context, repository, settings) }
    val pendingShare = MutableStateFlow<SharedImport?>(null)

    /** For saves that must finish even if the screen that started them is gone. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class InkshelfApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
