package com.libreread.app.engine

data class FootnoteItem(
    val id: String,
    val marker: String,
    val text: String
)

data class DocumentChapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>,
    val footnotes: List<FootnoteItem> = emptyList()
) {
    val fullText: String
        get() = paragraphs.joinToString("\n\n")
}

data class SearchHit(
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val matchStart: Int,
    val matchEnd: Int,
    val preview: String
)

data class ParsedDocument(
    val title: String,
    val author: String,
    val chapters: List<DocumentChapter>,
    val comicEntryNames: List<String> = emptyList()
) {
    fun search(query: String): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val hits = mutableListOf<SearchHit>()
        val needle = query.lowercase()
        chapters.forEach { chapter ->
            chapter.paragraphs.forEachIndexed { pIdx, para ->
                val lower = para.lowercase()
                var start = lower.indexOf(needle)
                while (start >= 0) {
                    val snippetStart = (start - 30).coerceAtLeast(0)
                    val snippetEnd = (start + needle.length + 50).coerceAtMost(para.length)
                    hits.add(
                        SearchHit(
                            chapterIndex = chapter.index,
                            paragraphIndex = pIdx,
                            matchStart = start,
                            matchEnd = start + needle.length,
                            preview = para.substring(snippetStart, snippetEnd)
                        )
                    )
                    start = lower.indexOf(needle, start + needle.length)
                }
            }
        }
        return hits
    }
}
