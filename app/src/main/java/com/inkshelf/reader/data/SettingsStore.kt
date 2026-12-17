package com.inkshelf.reader.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ReaderTheme(val label: String) { Light("Light"), Sepia("Sepia"), Dark("Dark"), Black("Black") }
enum class AppTheme(val label: String) { System("System"), Light("Light"), Dark("Dark") }

data class Settings(
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.6f,
    val serif: Boolean = true,
    val readerTheme: ReaderTheme = ReaderTheme.Dark,
    val keepScreenOn: Boolean = true,
    val appTheme: AppTheme = AppTheme.System,
    val dynamicColor: Boolean = true,
    val speechRate: Float = 1f,
    val speechPitch: Float = 1f,
    /** Name of the Android TTS voice, or null for the engine default. */
    val voice: String? = null,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val fontSize = floatPreferencesKey("font_size")
        val lineHeight = floatPreferencesKey("line_height")
        val serif = booleanPreferencesKey("serif")
        val readerTheme = stringPreferencesKey("reader_theme")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val appTheme = stringPreferencesKey("app_theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val speechRate = floatPreferencesKey("speech_rate")
        val speechPitch = floatPreferencesKey("speech_pitch")
        val voice = stringPreferencesKey("voice")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            fontSize = this[Keys.fontSize] ?: d.fontSize,
            lineHeight = this[Keys.lineHeight] ?: d.lineHeight,
            serif = this[Keys.serif] ?: d.serif,
            readerTheme = this[Keys.readerTheme]?.let { v -> ReaderTheme.entries.firstOrNull { it.name == v } } ?: d.readerTheme,
            keepScreenOn = this[Keys.keepScreenOn] ?: d.keepScreenOn,
            appTheme = this[Keys.appTheme]?.let { v -> AppTheme.entries.firstOrNull { it.name == v } } ?: d.appTheme,
            dynamicColor = this[Keys.dynamicColor] ?: d.dynamicColor,
            speechRate = this[Keys.speechRate] ?: d.speechRate,
            speechPitch = this[Keys.speechPitch] ?: d.speechPitch,
            voice = this[Keys.voice],
        )
    }

    suspend fun setFontSize(v: Float) = context.dataStore.edit { it[Keys.fontSize] = v }
    suspend fun setLineHeight(v: Float) = context.dataStore.edit { it[Keys.lineHeight] = v }
    suspend fun setSerif(v: Boolean) = context.dataStore.edit { it[Keys.serif] = v }
    suspend fun setReaderTheme(v: ReaderTheme) = context.dataStore.edit { it[Keys.readerTheme] = v.name }
    suspend fun setKeepScreenOn(v: Boolean) = context.dataStore.edit { it[Keys.keepScreenOn] = v }
    suspend fun setAppTheme(v: AppTheme) = context.dataStore.edit { it[Keys.appTheme] = v.name }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[Keys.dynamicColor] = v }
    suspend fun setSpeechRate(v: Float) = context.dataStore.edit { it[Keys.speechRate] = v }
    suspend fun setSpeechPitch(v: Float) = context.dataStore.edit { it[Keys.speechPitch] = v }
    suspend fun setVoice(v: String?) = context.dataStore.edit {
        if (v == null) it.remove(Keys.voice) else it[Keys.voice] = v
    }
}
