package com.inkshelf.reader.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inkshelf.reader.data.AppTheme
import com.inkshelf.reader.data.ReaderTheme
import com.inkshelf.reader.data.Settings
import com.inkshelf.reader.ui.common.appContainer
import com.inkshelf.reader.ui.reader.LabeledSlider
import com.inkshelf.reader.ui.reader.SwitchRow
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(contentPadding: PaddingValues) {
    val container = appContainer()
    val store = container.settings
    val scope = container.appScope
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = Settings())
    LaunchedEffect(Unit) { container.narrator.warmUp() }

    Scaffold(modifier = Modifier.padding(contentPadding), topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Section("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.entries.forEach { t ->
                    FilterChip(settings.appTheme == t, { scope.launch { store.setAppTheme(t) } }, label = { Text(t.label) })
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow("Colours from wallpaper", settings.dynamicColor) { scope.launch { store.setDynamicColor(it) } }
            }

            Section("Reader")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.entries.forEach { t ->
                    FilterChip(settings.readerTheme == t, { scope.launch { store.setReaderTheme(t) } }, label = { Text(t.label) })
                }
            }
            LabeledSlider("Text size", "${settings.fontSize.toInt()}", settings.fontSize, 13f..32f, 18) {
                scope.launch { store.setFontSize(it) }
            }
            LabeledSlider("Line spacing", "%.1f".format(settings.lineHeight), settings.lineHeight, 1.2f..2.2f, 9) {
                scope.launch { store.setLineHeight(it) }
            }
            SwitchRow("Serif font", settings.serif) { scope.launch { store.setSerif(it) } }
            SwitchRow("Keep screen on while reading", settings.keepScreenOn) { scope.launch { store.setKeepScreenOn(it) } }

            Section("Listening")
            LabeledSlider("Speed", "%.1f×".format(settings.speechRate), settings.speechRate, 0.5f..2.5f, 19) {
                scope.launch { store.setSpeechRate(it) }
            }
            LabeledSlider("Pitch", "%.1f".format(settings.speechPitch), settings.speechPitch, 0.5f..2f, 14) {
                scope.launch { store.setSpeechPitch(it) }
            }
            VoicePicker(settings.voice)
            TtsSettingsLink()

            Section("History")
            TextButton(onClick = { scope.launch { container.repository.clearHistory() } }) { Text("Clear reading history") }

            Text(
                "Everything is stored on this phone only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 12.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/** Picks one of the phone's installed TTS voices. */
@Composable
fun VoicePicker(selected: String?) {
    val container = appContainer()
    val voices by container.narrator.voices.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    val current = voices.firstOrNull { it.id == selected }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable { container.narrator.refreshVoices(); open = true }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Voice", style = MaterialTheme.typography.bodyMedium)
                Text(
                    current?.let { "${it.locale} · ${it.label}" } ?: "Phone default",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("${voices.size} available", style = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Phone default") },
                onClick = { open = false; container.appScope.launch { container.settings.setVoice(null) } },
            )
            voices.forEach { v ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(v.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                v.locale + if (v.needsNetwork) " · needs internet" else "",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    },
                    onClick = { open = false; container.appScope.launch { container.settings.setVoice(v.id) } },
                )
            }
        }
    }
}

@Composable
private fun TtsSettingsLink() {
    val context = LocalContext.current
    TextButton(onClick = {
        try {
            context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }) { Text("Get more voices (Android text-to-speech settings)") }
}
