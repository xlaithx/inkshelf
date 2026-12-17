package com.inkshelf.reader.ui.common

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.inkshelf.reader.AppContainer
import com.inkshelf.reader.InkshelfApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as InkshelfApp).container

@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}

private val coverPalettes = listOf(
    Color(0xFF7A2E2E) to Color(0xFF2B1416),
    Color(0xFF2E4A7A) to Color(0xFF121A2B),
    Color(0xFF3E6B4A) to Color(0xFF13231A),
    Color(0xFF6B4A8E) to Color(0xFF1E1529),
    Color(0xFF8E6A2E) to Color(0xFF2B2010),
    Color(0xFF2E6E73) to Color(0xFF10262A),
)

/** The novel's cover image, or a generated one with its title. */
@Composable
fun NovelCover(title: String, coverPath: String?, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, coverPath) {
        value = coverPath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(File(path).absolutePath)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    val shape = RoundedCornerShape(8.dp)
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = title, contentScale = ContentScale.Crop, modifier = modifier.clip(shape))
    } else {
        val (top, bottom) = coverPalettes[abs(title.hashCode()) % coverPalettes.size]
        Box(
            modifier.clip(shape).background(Brush.verticalGradient(listOf(top, bottom))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title,
                color = Color(0xFFF6EBD9),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}

fun relativeTime(millis: Long): String {
    val diff = System.currentTimeMillis() - millis
    val minute = 60_000L
    return when {
        diff < minute -> "just now"
        diff < 60 * minute -> "${diff / minute} min ago"
        diff < 24 * 60 * minute -> "${diff / (60 * minute)} h ago"
        diff < 7 * 24 * 60 * minute -> "${diff / (24 * 60 * minute)} d ago"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
    }
}

fun percent(f: Float): String = "${(f * 100).toInt().coerceIn(0, 100)}%"
