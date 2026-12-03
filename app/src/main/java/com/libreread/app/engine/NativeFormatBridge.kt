package com.libreread.app.engine

import com.libreread.app.data.BookFormat

/**
 * Extension bridge for binary formats that require native C/C++ decoders
 * (MOBI, AZW3, DJVU, legacy DOC, CHM, CBR/RAR).
 *
 * To enable full native rendering for these formats, add MuPDF Android SDK
 * (com.artifex.mupdf:viewer) and junrar to app/build.gradle.kts and wire
 * their document openers here.
 */
object NativeFormatBridge {
    fun parseFallback(fileName: String, format: BookFormat): ParsedDocument {
        val title = fileName.substringBeforeLast('.')
        return ParsedDocument(
            title = title,
            author = "${format.displayName} Document",
            chapters = listOf(
                DocumentChapter(
                    index = 0,
                    title = title,
                    paragraphs = listOf(
                        "Format detected: ${format.displayName}.",
                        "This open-source pure-Kotlin build includes native-free engines for PDF, EPUB, FB2, DOCX, ODT, RTF, TXT, Markdown, CBZ, and ZIP archives.",
                        "To enable ${format.displayName} decoding, add the optional MuPDF / Junrar dependency in app/build.gradle.kts and connect it in NativeFormatBridge.kt."
                    )
                )
            )
        )
    }
}
