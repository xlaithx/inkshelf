package com.inkshelf.reader.importer

import android.util.Xml
import com.inkshelf.reader.data.ParsedChapter
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.URLDecoder
import java.util.zip.ZipInputStream

data class EpubBook(
    val title: String?,
    val author: String?,
    val description: String?,
    val cover: ByteArray?,
    val chapters: List<ParsedChapter>,
)

/** Reads an EPUB 2 or 3 file: metadata, cover and the spine as chapters. */
object EpubParser {
    private const val MAX_ENTRY = 20 * 1024 * 1024

    fun parse(input: InputStream): EpubBook {
        val files = HashMap<String, ByteArray>()
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) files[entry.name] = zip.readBytes().also { require(it.size <= MAX_ENTRY) }
            }
        }

        val opfPath = files["META-INF/container.xml"]?.let { rootFile(it) }
            ?: files.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
            ?: error("This EPUB has no package file.")
        val opf = files[opfPath] ?: error("This EPUB is missing $opfPath.")
        val base = opfPath.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        val pkg = readPackage(opf)

        fun resolve(href: String): String = normalize(base + URLDecoder.decode(href.substringBefore('#'), "UTF-8"))

        val coverHref = pkg.manifest.values.firstOrNull { "cover-image" in it.properties }?.href
            ?: pkg.coverId?.let { pkg.manifest[it]?.href }
        val cover = coverHref?.let { files[resolve(it)] }

        val chapters = ArrayList<ParsedChapter>()
        for (idref in pkg.spine) {
            val item = pkg.manifest[idref] ?: continue
            if (!item.mediaType.contains("html")) continue
            val html = files[resolve(item.href)]?.toString(Charsets.UTF_8) ?: continue
            val (heading, body) = HtmlText.convert(html)
            if (body.length < 40 && heading == null) continue // cover or blank page
            chapters += ParsedChapter(heading ?: "Chapter ${chapters.size + 1}", body)
        }
        return EpubBook(pkg.title, pkg.author, pkg.description?.let { HtmlText.convert(it).second }, cover, chapters)
    }

    private class Item(val href: String, val mediaType: String, val properties: String)
    private class Package(
        val title: String?,
        val author: String?,
        val description: String?,
        val coverId: String?,
        val manifest: Map<String, Item>,
        val spine: List<String>,
    )

    private fun rootFile(xml: ByteArray): String? {
        val p = parser(xml)
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.START_TAG && p.name == "rootfile") {
                return p.getAttributeValue(null, "full-path")
            }
        }
        return null
    }

    private fun readPackage(xml: ByteArray): Package {
        val p = parser(xml)
        var title: String? = null
        var author: String? = null
        var description: String? = null
        var coverId: String? = null
        val manifest = LinkedHashMap<String, Item>()
        val spine = ArrayList<String>()
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType != XmlPullParser.START_TAG) continue
            when (p.name.substringAfter(':')) {
                "title" -> if (title == null) title = p.nextText().trim().ifEmpty { null }
                "creator" -> if (author == null) author = p.nextText().trim().ifEmpty { null }
                "description" -> if (description == null) description = p.nextText().trim().ifEmpty { null }
                "meta" -> if (p.getAttributeValue(null, "name") == "cover") coverId = p.getAttributeValue(null, "content")
                "item" -> {
                    val id = p.getAttributeValue(null, "id") ?: continue
                    manifest[id] = Item(
                        href = p.getAttributeValue(null, "href") ?: continue,
                        mediaType = p.getAttributeValue(null, "media-type") ?: "",
                        properties = p.getAttributeValue(null, "properties") ?: "",
                    )
                }
                "itemref" -> p.getAttributeValue(null, "idref")?.let { spine += it }
            }
        }
        return Package(title, author, description, coverId, manifest, spine)
    }

    private fun parser(xml: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(xml.inputStream(), null)
    }

    private fun normalize(path: String): String {
        val out = ArrayList<String>()
        for (part in path.split('/')) {
            when (part) {
                "", "." -> {}
                ".." -> if (out.isNotEmpty()) out.removeAt(out.lastIndex)
                else -> out += part
            }
        }
        return out.joinToString("/")
    }
}

/** A small HTML to light-markdown converter for EPUB chapters. */
object HtmlText {
    private val dropBlocks = Regex("(?is)<(head|script|style|nav)\\b.*?</\\1>")
    private val headingTag = Regex("(?is)<h([1-3])\\b[^>]*>(.*?)</h\\1>")
    private val tag = Regex("(?s)<[^>]+>")

    /** Returns the first heading (used as the chapter title) and the body text. */
    fun convert(html: String): Pair<String?, String> {
        var s = dropBlocks.replace(html, "")
        var title: String? = null
        headingTag.find(s)?.let { m ->
            val t = decode(tag.replace(m.groupValues[2], " ")).replace(Regex("\\s+"), " ").trim()
            if (t.isNotEmpty() && t.length < 160) {
                title = t
                s = s.removeRange(m.range)
            }
        }
        s = s.replace(Regex("(?i)<(em|i)\\b[^>]*>"), "*").replace(Regex("(?i)</(em|i)>"), "*")
            .replace(Regex("(?i)<(strong|b)\\b[^>]*>"), "**").replace(Regex("(?i)</(strong|b)>"), "**")
            .replace(Regex("(?i)<hr\\b[^>]*>"), "\n\n* * *\n\n")
            .replace(Regex("(?i)<br\\b[^>]*>"), "\n")
            .replace(Regex("(?i)<h[1-6]\\b[^>]*>"), "\n\n### ")
            .replace(Regex("(?i)</(p|div|h[1-6]|li|blockquote|section|tr)>"), "\n\n")
            .replace(Regex("(?i)<li\\b[^>]*>"), "• ")
        // Whitespace inside HTML is not meaningful; newlines we added are.
        s = tag.replace(s, "").replace(Regex("[ \\t\\x0B\\f]+"), " ")
        s = decode(s)
        val text = s.split(Regex("\n\\s*\n"))
            .map { block -> block.lines().joinToString(" ") { it.trim() }.trim() }
            .filter { it.isNotEmpty() && it != "*" && it != "**" && it != "###" }
            .joinToString("\n\n")
        return title to text
    }

    private val named = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "mdash" to "—", "ndash" to "–", "hellip" to "…", "lsquo" to "‘", "rsquo" to "’",
        "ldquo" to "“", "rdquo" to "”", "copy" to "©", "shy" to "",
    )

    private fun decode(s: String): String = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);").replace(s) { m ->
        val v = m.groupValues[1]
        when {
            v.startsWith("#x") -> v.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
            v.startsWith("#") -> v.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
            else -> named[v.lowercase()] ?: m.value
        }
    }
}
