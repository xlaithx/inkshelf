package com.inkshelf.reader.importer

import com.inkshelf.reader.data.ParsedChapter
import com.inkshelf.reader.text.TextFormat

/**
 * Splits one block of text (a pasted doc, a .txt or .md file) into chapters.
 *
 * 1. Lines that look like chapter headings ("# Chapter 12: The Ford", "Chapter 3", "Prologue").
 * 2. Otherwise, the most common markdown heading level that appears at least twice.
 * 3. Otherwise the whole text is one chapter.
 */
object ChapterSplitter {
    private const val KEYWORDS = "chapter|ch\\.|prologue|epilogue|interlude|side story|extra|afterword|foreword"

    // With a markdown marker any chapter-ish heading counts.
    private val markedHeading = Regex(
        """^\s{0,3}#{1,6}\s+[*_]{0,2}\s*((?:$KEYWORDS)\b.{0,120}?)\s*[*_]{0,2}\s*#*\s*$""",
        RegexOption.IGNORE_CASE,
    )

    // Without a marker, be stricter so prose that starts with "Chapter" is not cut.
    private val bareHeading = Regex(
        """^\s*[*_]{0,2}\s*((?:chapter|ch\.?)\s*(\d+|[ivxlcdm]+|[a-z]+(?:[- ][a-z]+)?)(?:\s*[:.\-–—]\s*.{0,80}|\s*)|prologue(?:\s*[:.\-–—]\s*.{0,80})?|epilogue(?:\s*[:.\-–—]\s*.{0,80})?|interlude(?:\s*[:.\-–—]\s*.{0,80})?)\s*[*_]{0,2}\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val mdHeading = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")

    private val numberWords = setOf(
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen",
        "nineteen", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety",
        "hundred", "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth",
        "ninth", "tenth", "final", "last",
    )

    fun split(raw: String, fallbackTitle: String): List<ParsedChapter> {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = text.split('\n')

        var cuts: List<Pair<Int, String>> = lines.mapIndexedNotNull { i, line ->
            chapterTitle(line)?.let { i to it }
        }

        if (cuts.isEmpty()) {
            val heads = lines.mapIndexedNotNull { i, line ->
                mdHeading.matchEntire(line)?.let { Triple(i, it.groupValues[1].length, it.groupValues[2]) }
            }
            val level = heads.groupingBy { it.second }.eachCount().filter { it.value >= 2 }.keys.minOrNull()
            if (level != null) cuts = heads.filter { it.second == level }.map { it.first to clean(it.third) }
        }

        if (cuts.isEmpty()) {
            val body = text.trim()
            return if (body.isBlank()) emptyList() else listOf(ParsedChapter(fallbackTitle, body))
        }

        val out = ArrayList<ParsedChapter>()
        val preface = bodyOf(lines, 0, cuts.first().first)
        // A long block before the first chapter is real text (a foreword); a short one is just the book title.
        if (preface.length > 600) out += ParsedChapter("Preface", preface)
        cuts.forEachIndexed { k, (start, title) ->
            val end = if (k + 1 < cuts.size) cuts[k + 1].first else lines.size
            val body = bodyOf(lines, start + 1, end)
            if (body.isNotBlank()) out += ParsedChapter(title, body)
        }
        return out
    }

    /** The first level-1 heading that is not a chapter, e.g. "# Ninth Life". */
    fun guessBookTitle(raw: String): String? = raw.lineSequence().take(40).firstNotNullOfOrNull { line ->
        val m = mdHeading.matchEntire(line) ?: return@firstNotNullOfOrNull null
        if (m.groupValues[1].length == 1 && chapterTitle(line) == null) clean(m.groupValues[2]) else null
    }

    private fun chapterTitle(line: String): String? {
        if (line.length > 160) return null
        markedHeading.matchEntire(line)?.let { return clean(it.groupValues[1]) }
        val m = bareHeading.matchEntire(line) ?: return null
        val token = m.groupValues[2].lowercase()
        if (token.isNotEmpty() && !token[0].isDigit() && !token.matches(Regex("[ivxlcdm]+"))) {
            if (token.split('-', ' ').any { it !in numberWords }) return null
        }
        return clean(m.groupValues[1])
    }

    /** Lines [from, to) joined, with trailing headings (like "# Part Two") dropped. */
    private fun bodyOf(lines: List<String>, from: Int, to: Int): String {
        val part = lines.subList(from, to).toMutableList()
        while (part.isNotEmpty() && (part.last().isBlank() || mdHeading.matches(part.last()))) part.removeAt(part.lastIndex)
        return part.joinToString("\n").trim()
    }

    private fun clean(title: String): String =
        TextFormat.plain(title.trim().trim('#', ' ')).replace(Regex("\\s+"), " ").trim()
}
