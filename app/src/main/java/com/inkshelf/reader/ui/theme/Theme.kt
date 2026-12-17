package com.inkshelf.reader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.inkshelf.reader.data.AppTheme
import com.inkshelf.reader.data.ReaderTheme

private val Dark = darkColorScheme(
    primary = Color(0xFFE9B872),
    onPrimary = Color(0xFF2A1C05),
    primaryContainer = Color(0xFF4A3618),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD7C3E8),
    background = Color(0xFF15131A),
    surface = Color(0xFF15131A),
    surfaceContainer = Color(0xFF1F1C25),
    surfaceContainerHigh = Color(0xFF2A2630),
)

private val Light = lightColorScheme(
    primary = Color(0xFF7A5418),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF281800),
    secondary = Color(0xFF66587A),
    background = Color(0xFFFFF8F2),
    surface = Color(0xFFFFF8F2),
)

@Composable
fun InkshelfTheme(appTheme: AppTheme, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = when (appTheme) {
        AppTheme.System -> isSystemInDarkTheme()
        AppTheme.Light -> false
        AppTheme.Dark -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Page and text colours for the reading screen, separate from the app theme. */
data class ReaderColors(val background: Color, val text: Color, val muted: Color, val highlight: Color)

fun ReaderTheme.colors(): ReaderColors = when (this) {
    ReaderTheme.Light -> ReaderColors(Color(0xFFFDFCF9), Color(0xFF1D1B18), Color(0xFF6F6A62), Color(0x33E9B872))
    ReaderTheme.Sepia -> ReaderColors(Color(0xFFF4ECD8), Color(0xFF3B2F22), Color(0xFF7D6B55), Color(0x40C08A3E))
    ReaderTheme.Dark -> ReaderColors(Color(0xFF1A1820), Color(0xFFD9D4CC), Color(0xFF8E887F), Color(0x33E9B872))
    ReaderTheme.Black -> ReaderColors(Color.Black, Color(0xFFC8C3BA), Color(0xFF7A756D), Color(0x33E9B872))
}
