package com.libreread.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.Html
import com.libreread.app.data.BookFormat
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Pure-Kotlin offline document parser supporting EPUB, FB2, DOCX, ODT, RTF, TXT,
 * Markdown (.md), CBZ, and direct ZIP archive streaming without unpacking to disk.
 */
object DocumentParser {

    fun parse(context: Context, uri: Uri, fileName: String, format: BookFormat): ParsedDocument {
        val resolver = context.contentResolver
        return when (format) {
            BookFormat.TXT, BookFormat.MD -> {
                val text = resolver.openInputStream(uri)?.use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                }.orEmpty()
                parsePlainOrMarkdown(fileName, text, isMarkdown = format == BookFormat.MD)
            }
            BookFormat.RTF -> {
                val raw = resolver.openInputStream(uri)?.use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                }.orEmpty()
                parseRtf(fileName, raw)
            }
            BookFormat.EPUB -> {
                resolver.openInputStream(uri)?.use { parseEpub(fileName, it) }
                    ?: emptyDoc(fileName)
            }
            BookFormat.FB2 -> {
                resolver.openInputStream(uri)?.use { parseFb2(fileName, it) }
                    ?: emptyDoc(fileName)
            }
            BookFormat.DOCX -> {
                resolver.openInputStream(uri)?.use { parseDocx(fileName, it) }
                    ?: emptyDoc(fileName)
            }
            BookFormat.ODT -> {
                resolver.openInputStream(uri)?.use { parseOdt(fileName, it) }
                    ?: emptyDoc(fileName)
            }
            BookFormat.CBZ, BookFormat.ZIP -> {
                resolver.openInputStream(uri)?.use { inspectZipOrCbz(fileName, it) }
                    ?: emptyDoc(fileName)
            }
            else -> NativeFormatBridge.parseFallback(fileName, format)
        }
    }

    fun loadComicPageFromZip(context: Context, uri: Uri, entryName: String): Bitmap? {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == entryName) {
                        return BitmapFactory.decodeStream(zis)
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return null
    }

    private fun parsePlainOrMarkdown(fileName: String, raw: String, isMarkdown: Boolean): ParsedDocument {
        val cleanTitle = fileName.substringBeforeLast('.')
        if (!isMarkdown) {
            val paras = raw.split(Regex("\\r?\\n\\s*\\r?\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(raw.trim()) }
            return ParsedDocument(
                title = cleanTitle,
                author = "Unknown Author",
                chapters = listOf(DocumentChapter(0, cleanTitle, paras))
            )
        }

        // Split Markdown into chapters by # / ## headings
        val chapters = mutableListOf<DocumentChapter>()
        var currentTitle = cleanTitle
        val currentParas = mutableListOf<String>()
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("# ") || trimmed.startsWith("## ")) {
                if (currentParas.isNotEmpty()) {
                    chapters.add(DocumentChapter(chapters.size, currentTitle, currentParas.toList()))
                    currentParas.clear()
                }
                currentTitle = trimmed.trimStart('#', ' ')
            } else if (trimmed.isNotEmpty()) {
                val cleaned = trimmed
                    .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                    .replace(Regex("__(.+?)__"), "$1")
                    .replace(Regex("`(.+?)`"), "$1")
                currentParas.add(cleaned)
            }
        }
        if (currentParas.isNotEmpty() || chapters.isEmpty()) {
            chapters.add(DocumentChapter(chapters.size, currentTitle, currentParas.ifEmpty { listOf("") }))
        }
        return ParsedDocument(title = cleanTitle, author = "Markdown Document", chapters = chapters)
    }

    private fun parseRtf(fileName: String, raw: String): ParsedDocument {
        val text = raw
            .replace(Regex("\\\\par[d]?"), "\n\n")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace("{", "")
            .replace("}", "")
            .trim()
        return parsePlainOrMarkdown(fileName, text, isMarkdown = false)
    }

    private fun parseEpub(fileName: String, stream: InputStream): ParsedDocument {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(BufferedInputStream(stream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && (
                        entry.name.endsWith(".opf", true) ||
                            entry.name.endsWith(".xhtml", true) ||
                            entry.name.endsWith(".html", true) ||
                            entry.name.endsWith(".htm", true)
                        )
                ) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        var bookTitle = fileName.substringBeforeLast('.')
        var bookAuthor = "Unknown Author"
        val htmlEntries = entries.keys
            .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
            .sorted()

        // Extract basic metadata from OPF if present
        entries.entries.firstOrNull { it.key.endsWith(".opf", true) }?.value?.let { opfBytes ->
            val opfText = opfBytes.toString(StandardCharsets.UTF_8)
            Regex("<dc:title[^>]*>(.*?)</dc:title>", RegexOption.DOT_MATCHES_ALL)
                .find(opfText)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { bookTitle = stripHtml(it) }
            Regex("<dc:creator[^>]*>(.*?)</dc:creator>", RegexOption.DOT_MATCHES_ALL)
                .find(opfText)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { bookAuthor = stripHtml(it) }
        }

        val chapters = htmlEntries.mapIndexedNotNull { idx, name ->
            val html = entries[name]?.toString(StandardCharsets.UTF_8).orEmpty()
            val footnotes = extractHtmlFootnotes(html)
            val plain = stripHtml(html)
            val paras = plain.split(Regex("\\r?\\n\\s*\\r?\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (paras.isEmpty()) null
            else DocumentChapter(
                index = idx,
                title = paras.first().take(60),
                paragraphs = paras,
                footnotes = footnotes
            )
        }

        return ParsedDocument(
            title = bookTitle,
            author = bookAuthor,
            chapters = chapters.ifEmpty { listOf(DocumentChapter(0, bookTitle, listOf("Empty EPUB document."))) }
        )
    }

    private fun extractHtmlFootnotes(html: String): List<FootnoteItem> {
        val regex = Regex(
            "<aside[^>]*epub:type=[\"']footnote[\"'][^>]*id=[\"']([^\"']+)[\"'][^>]*>(.*?)</aside>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        return regex.findAll(html).mapIndexed { i, match ->
            FootnoteItem(
                id = match.groupValues[1],
                marker = "[${i + 1}]",
                text = stripHtml(match.groupValues[2]).trim()
            )
        }.toList()
    }

    private fun parseFb2(fileName: String, stream: InputStream): ParsedDocument {
        val xmlBytes = stream.readBytes()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var title = fileName.substringBeforeLast('.')
        var author = "Unknown Author"
        val paragraphs = mutableListOf<String>()
        val footnotes = mutableListOf<FootnoteItem>()
        var inNotesBody = false
        var currentTag = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "body" && parser.getAttributeValue(null, "name") == "notes") {
                        inNotesBody = true
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "book-title" -> title = text
                            "last-name" -> author = text
                            "p" -> if (inNotesBody) {
                                footnotes.add(FootnoteItem("fn_${footnotes.size + 1}", "[${footnotes.size + 1}]", text))
                            } else {
                                paragraphs.add(text)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "body") inNotesBody = false
                    currentTag = ""
                }
            }
            event = parser.next()
        }

        return ParsedDocument(
            title = title,
            author = author,
            chapters = listOf(
                DocumentChapter(
                    index = 0,
                    title = title,
                    paragraphs = paragraphs.ifEmpty { listOf("Empty FB2 document.") },
                    footnotes = footnotes
                )
            )
        )
    }

    private fun parseDocx(fileName: String, stream: InputStream): ParsedDocument {
        var docXml: ByteArray? = null
        var footnotesXml: ByteArray? = null
        ZipInputStream(BufferedInputStream(stream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "word/document.xml" -> docXml = zis.readBytes()
                    "word/footnotes.xml" -> footnotesXml = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val paras = docXml?.let { extractXmlParagraphs(it, "p", "t") }.orEmpty()
        val fns = footnotesXml?.let { extractXmlParagraphs(it, "p", "t") }
            ?.mapIndexed { idx, txt -> FootnoteItem("docx_fn_$idx", "[${idx + 1}]", txt) }
            .orEmpty()
        val cleanTitle = fileName.substringBeforeLast('.')
        return ParsedDocument(
            title = cleanTitle,
            author = "Word Document",
            chapters = listOf(
                DocumentChapter(0, cleanTitle, paras.ifEmpty { listOf("Empty DOCX document.") }, fns)
            )
        )
    }

    private fun parseOdt(fileName: String, stream: InputStream): ParsedDocument {
        var contentXml: ByteArray? = null
        ZipInputStream(BufferedInputStream(stream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "content.xml") {
                    contentXml = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        val paras = contentXml?.let { extractXmlParagraphs(it, "p", "p") }.orEmpty()
        val cleanTitle = fileName.substringBeforeLast('.')
        return ParsedDocument(
            title = cleanTitle,
            author = "OpenDocument Text",
            chapters = listOf(DocumentChapter(0, cleanTitle, paras.ifEmpty { listOf("Empty ODT document.") }))
        )
    }

    private fun inspectZipOrCbz(fileName: String, stream: InputStream): ParsedDocument {
        val imageEntries = mutableListOf<String>()
        var nestedBookText: String? = null
        ZipInputStream(BufferedInputStream(stream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val lower = entry.name.lowercase()
                    when {
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                            lower.endsWith(".png") || lower.endsWith(".webp") -> imageEntries.add(entry.name)
                        nestedBookText == null && (lower.endsWith(".txt") || lower.endsWith(".md")) -> {
                            nestedBookText = zis.readBytes().toString(StandardCharsets.UTF_8)
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }
        imageEntries.sort()
        val cleanTitle = fileName.substringBeforeLast('.')
        return if (imageEntries.isNotEmpty()) {
            ParsedDocument(
                title = cleanTitle,
                author = "Archive (${imageEntries.size} pages)",
                chapters = emptyList(),
                comicEntryNames = imageEntries
            )
        } else {
            parsePlainOrMarkdown(
                cleanTitle,
                nestedBookText ?: "No supported image or text entries found inside archive.",
                isMarkdown = false
            )
        }
    }

    private fun extractXmlParagraphs(bytes: ByteArray, paraTag: String, textTag: String): List<String> {
        val result = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        val sb = StringBuilder()
        var inPara = false
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == paraTag) {
                        inPara = true
                        sb.clear()
                    }
                    if (local == textTag) inText = true
                }
                XmlPullParser.TEXT -> {
                    if (inPara && (inText || paraTag == textTag)) {
                        sb.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == textTag) inText = false
                    if (local == paraTag) {
                        val line = sb.toString().trim()
                        if (line.isNotEmpty()) result.add(line)
                        inPara = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun stripHtml(html: String): String =
        Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()

    private fun emptyDoc(fileName: String) = ParsedDocument(
        title = fileName.substringBeforeLast('.'),
        author = "Unknown Author",
        chapters = listOf(DocumentChapter(0, fileName, listOf("Unable to open document.")))
    )
}
