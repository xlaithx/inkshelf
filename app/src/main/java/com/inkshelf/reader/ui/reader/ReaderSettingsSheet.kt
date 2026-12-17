package com.inkshelf.reader.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.inkshelf.reader.data.ReaderTheme
import com.inkshelf.reader.data.Settings
import com.inkshelf.reader.ui.common.appContainer
import com.inkshelf.reader.ui.settings.VoicePicker
import kotlinx.coroutines.launch

@Composable
fun ReaderSettingsSheet(settings: Settings, onDismiss: () -> Unit) {
    val container = appContainer()
    val store = container.settings
    val scope = container.appScope
    LaunchedEffect(Unit) { container.narrator.warmUp() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Theme", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.entries.forEach { t ->
                    FilterChip(
                        selected = settings.readerTheme == t,
                        onClick = { scope.launch { store.setReaderTheme(t) } },
                        label = { Text(t.label) },
                    )
                }
            }
            LabeledSlider("Text size", "${settings.fontSize.toInt()}", settings.fontSize, 13f..32f, 18) {
                scope.launch { store.setFontSize(it) }
            }
            LabeledSlider("Line spacing", "%.1f".format(settings.lineHeight), settings.lineHeight, 1.2f..2.2f, 9) {
                scope.launch { store.setLineHeight(it) }
            }
            SwitchRow("Serif font", settings.serif) { scope.launch { store.setSerif(it) } }
            SwitchRow("Keep screen on", settings.keepScreenOn) { scope.launch { store.setKeepScreenOn(it) } }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Listening", style = MaterialTheme.typography.titleSmall)
            LabeledSlider("Speed", "%.1f×".format(settings.speechRate), settings.speechRate, 0.5f..2.5f, 19) {
                scope.launch { store.setSpeechRate(it) }
            }
            LabeledSlider("Pitch", "%.1f".format(settings.speechPitch), settings.speechPitch, 0.5f..2f, 14) {
                scope.launch { store.setSpeechPitch(it) }
            }
            VoicePicker(settings.voice)
            Text(
                "Tip: long-press any paragraph to listen from there.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: String,
    current: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = current, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
