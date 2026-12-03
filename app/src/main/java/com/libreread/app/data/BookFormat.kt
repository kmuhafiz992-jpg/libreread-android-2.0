package com.libreread.app.data

enum class LayoutKind {
    REFLOWABLE,
    FIXED_PDF,
    COMIC_ARCHIVE,
    NATIVE_EXTENSION
}

enum class BookFormat(
    val extensions: List<String>,
    val displayName: String,
    val layoutKind: LayoutKind
) {
    EPUB(listOf("epub"), "EPUB", LayoutKind.REFLOWABLE),
    FB2(listOf("fb2"), "FB2", LayoutKind.REFLOWABLE),
    MOBI(listOf("mobi", "prc"), "MOBI", LayoutKind.NATIVE_EXTENSION),
    AZW3(listOf("azw3", "azw", "kf8"), "AZW3", LayoutKind.NATIVE_EXTENSION),
    PDF(listOf("pdf"), "PDF", LayoutKind.FIXED_PDF),
    DJVU(listOf("djvu", "djv"), "DJVU", LayoutKind.NATIVE_EXTENSION),
    DOC(listOf("doc"), "DOC", LayoutKind.NATIVE_EXTENSION),
    DOCX(listOf("docx"), "DOCX", LayoutKind.REFLOWABLE),
    RTF(listOf("rtf"), "RTF", LayoutKind.REFLOWABLE),
    ODT(listOf("odt"), "ODT", LayoutKind.REFLOWABLE),
    TXT(listOf("txt"), "TXT", LayoutKind.REFLOWABLE),
    CHM(listOf("chm"), "CHM", LayoutKind.NATIVE_EXTENSION),
    MD(listOf("md", "markdown"), "Markdown", LayoutKind.REFLOWABLE),
    CBZ(listOf("cbz"), "CBZ", LayoutKind.COMIC_ARCHIVE),
    CBR(listOf("cbr"), "CBR", LayoutKind.NATIVE_EXTENSION),
    ZIP(listOf("zip"), "ZIP", LayoutKind.COMIC_ARCHIVE),
    RAR(listOf("rar"), "RAR", LayoutKind.NATIVE_EXTENSION);

    companion object {
        fun fromFileName(name: String): BookFormat? {
            val ext = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions }
        }
    }
}
