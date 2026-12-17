package com.inkshelf.reader.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

enum class BlockKind { Text, Heading, SceneBreak }

/** One paragraph of a chapter as the reader shows it and the narrator speaks it. */
data class Block(val kind: BlockKind, val text: AnnotatedString) {
    /** What text-to-speech should say for this block. Empty means skip it. */
    val speech: String get() = if (kind == BlockKind.SceneBreak) "" else text.text
}

object TextFormat {
    private val sceneBreak = Regex("""^\s*(([*\-_~•·]\s*){3,}|⁂|#)\s*$""")
    private val heading = Regex("""^\s{0,3}#{1,6}\s+(.+?)\s*#*\s*$""")

    fun parse(content: String): List<Block> {
        val text = content.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (text.isEmpty()) return emptyList()
        // Paragraphs are separated by blank lines. Plain .txt files often use one line per
        // paragraph instead, so fall back to single newlines when there are no blank lines.
        val rawBlocks = if (text.contains(Regex("\n\\s*\n"))) text.split(Regex("\n\\s*\n")) else text.split('\n')
        val out = ArrayList<Block>(rawBlocks.size)
        for (raw in rawBlocks) {
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            // A heading line can sit directly above its paragraph with no blank line between.
            var rest = lines
            while (rest.isNotEmpty()) {
                val first = rest.first()
                val h = heading.matchEntire(first)
                when {
                    sceneBreak.matches(first) -> {
                        out += Block(BlockKind.SceneBreak, AnnotatedString("⁂"))
                        rest = rest.drop(1)
                    }
                    h != null -> {
                        out += Block(BlockKind.Heading, styled(h.groupValues[1]))
                        rest = rest.drop(1)
                    }
                    else -> {
                        val para = rest.joinToString(" ")
                        out += Block(BlockKind.Text, styled(para))
                        rest = emptyList()
                    }
                }
            }
        }
        return out
    }

    /** Turns *italic*, _italic_ and **bold** markers into styles and drops the markers. */
    fun styled(text: String): AnnotatedString {
        var bold = false
        var italic = false
        val run = StringBuilder()
        return buildAnnotatedString {
            fun flush() {
                if (run.isEmpty()) return
                val style = SpanStyle(
                    fontWeight = if (bold) FontWeight.Bold else null,
                    fontStyle = if (italic) FontStyle.Italic else null,
                )
                if (bold || italic) {
                    pushStyle(style)
                    append(run.toString())
                    pop()
                } else {
                    append(run.toString())
                }
                run.clear()
            }
            var i = 0
            while (i < text.length) {
                val c = text[i]
                val prev = if (i > 0) text[i - 1] else ' '
                val next = if (i + 1 < text.length) text[i + 1] else ' '
                when {
                    c == '\\' && next in "*_" -> {
                        run.append(next)
                        i += 2
                        continue
                    }
                    c == '*' && next == '*' -> {
                        flush()
                        bold = !bold
                        i += 2
                        continue
                    }
                    c == '*' && (italic || !next.isWhitespace()) -> {
                        flush()
                        italic = !italic
                    }
                    c == '_' && ((!italic && !prev.isLetterOrDigit() && !next.isWhitespace()) ||
                        (italic && !next.isLetterOrDigit())) -> {
                        flush()
                        italic = !italic
                    }
                    else -> run.append(c)
                }
                i++
            }
            flush()
        }
    }

    fun plain(text: String): String = styled(text).text
}
