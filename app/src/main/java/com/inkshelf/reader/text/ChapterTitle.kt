package com.inkshelf.reader.text

/**
 * Splits a stored title like "Chapter 5: Winter at the Ford" into "Chapter 5" and
 * "Winter at the Ford", so screens can show the number and the name separately.
 */
data class ChapterTitle(val label: String, val name: String?) {
    /** "Chapter 5 · Winter at the Ford", or just the label when there is no name. */
    val full: String get() = if (name.isNullOrBlank()) label else "$label · $name"

    companion object {
        private val prefix = Regex("""^\s*(chapter|ch\.?)\s*([0-9]+|[ivxlcdm]+)\b\s*[:.\-–—]?\s*(.*)$""", RegexOption.IGNORE_CASE)

        fun of(title: String, number: Int): ChapterTitle {
            val m = prefix.matchEntire(title)
            if (m != null) {
                val rest = m.groupValues[3].trim()
                return ChapterTitle("Chapter ${m.groupValues[2]}", rest.ifEmpty { null })
            }
            // Prologue, Epilogue, or a plain title: keep the order number for orientation.
            return if (title.isBlank()) ChapterTitle("Chapter $number", null) else ChapterTitle("Chapter $number", title.trim())
        }
    }
}
