package com.inkshelf.reader.importer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.inkshelf.reader.data.ParsedChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What one import found, before anything is saved. */
data class ImportPreview(
    val suggestedTitle: String? = null,
    val suggestedAuthor: String? = null,
    val suggestedDescription: String? = null,
    val cover: ByteArray? = null,
    val chapters: List<ParsedChapter> = emptyList(),
    val sources: List<String> = emptyList(),
)

class Importer(private val resolver: ContentResolver) {

    /**
     * Reads the picked files in natural name order ("ch 2" before "ch 10").
     * Each .txt/.md file is split by chapter headings, or becomes one chapter named after the file.
     */
    suspend fun readFiles(uris: List<Uri>): ImportPreview = withContext(Dispatchers.IO) {
        val named = uris.map { it to displayName(it) }.sortedWith { a, b -> naturalCompare(a.second, b.second) }
        var preview = ImportPreview(sources = named.map { it.second })
        val chapters = ArrayList<ParsedChapter>()
        for ((uri, name) in named) {
            val isEpub = name.endsWith(".epub", ignoreCase = true) ||
                resolver.getType(uri) == "application/epub+zip"
            if (isEpub) {
                val book = resolver.openInputStream(uri)?.use { EpubParser.parse(it) } ?: continue
                chapters += book.chapters
                preview = preview.copy(
                    suggestedTitle = preview.suggestedTitle ?: book.title,
                    suggestedAuthor = preview.suggestedAuthor ?: book.author,
                    suggestedDescription = preview.suggestedDescription ?: book.description,
                    cover = preview.cover ?: book.cover,
                )
            } else {
                val text = resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: continue
                val base = name.substringBeforeLast('.').replace('_', ' ').trim().ifEmpty { "Chapter ${chapters.size + 1}" }
                chapters += ChapterSplitter.split(text.removePrefix("\uFEFF"), base)
                if (named.size == 1) {
                    preview = preview.copy(suggestedTitle = ChapterSplitter.guessBookTitle(text))
                }
            }
        }
        preview.copy(chapters = chapters)
    }

    fun readText(text: String, fallbackTitle: String): ImportPreview = ImportPreview(
        suggestedTitle = ChapterSplitter.guessBookTitle(text),
        chapters = ChapterSplitter.split(text, fallbackTitle),
        sources = listOf("Pasted text"),
    )

    suspend fun readBytes(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)?.use { it.readBytes() }
    }

    private fun displayName(uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { return it }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    companion object {
        private val chunk = Regex("\\d+|\\D+")

        fun naturalCompare(a: String, b: String): Int {
            val x = chunk.findAll(a.lowercase()).map { it.value }.toList()
            val y = chunk.findAll(b.lowercase()).map { it.value }.toList()
            for (i in 0 until minOf(x.size, y.size)) {
                val p = x[i]
                val q = y[i]
                val c = if (p[0].isDigit() && q[0].isDigit()) {
                    p.trimStart('0').length.compareTo(q.trimStart('0').length).takeIf { it != 0 }
                        ?: p.trimStart('0').compareTo(q.trimStart('0'))
                } else {
                    p.compareTo(q)
                }
                if (c != 0) return c
            }
            return x.size.compareTo(y.size)
        }
    }
}
