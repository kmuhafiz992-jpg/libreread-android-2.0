package com.libreread.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ReadingStatus {
    UNREAD,
    TO_READ,
    READING,
    HAVE_READ
}

enum class LibrarySortOrder {
    LAST_READ,
    TITLE,
    AUTHOR,
    SERIES,
    FORMAT,
    FILE_SIZE
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val contentHash: String,
    val uriString: String,
    val displayPath: String,
    val title: String,
    val author: String = "Unknown Author",
    val series: String = "",
    val formatName: String,
    val fileSizeBytes: Long = 0L,
    val lastReadTimestamp: Long = 0L,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val currentChapterIndex: Int = 0,
    val scrollOffset: Int = 0,
    val isFavorite: Boolean = false,
    val readingStatus: String = ReadingStatus.UNREAD.name,
    val reviewText: String = "",
    val rating: Int = 0,
    val duplicatePaths: String = "" // Pipe-separated alternate paths with identical hash
) {
    val progressPercent: Float
        get() = if (totalPages <= 1) 0f else (currentPage.toFloat() / (totalPages - 1).coerceAtLeast(1)).coerceIn(0f, 1f)

    val hasDuplicates: Boolean
        get() = duplicatePaths.isNotBlank()
}

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String
)

@Entity(
    tableName = "book_collection_cross_ref",
    primaryKeys = ["contentHash", "collectionId"],
    indices = [Index("collectionId")]
)
data class BookCollectionCrossRef(
    val contentHash: String,
    val collectionId: Long
)

@Entity(
    tableName = "bookmarks",
    indices = [Index("contentHash")],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["contentHash"],
            childColumns = ["contentHash"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentHash: String,
    val chapterIndex: Int,
    val pageIndex: Int,
    val snippet: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "highlights_notes",
    indices = [Index("contentHash")],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["contentHash"],
            childColumns = ["contentHash"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HighlightNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentHash: String,
    val bookTitle: String,
    val chapterIndex: Int,
    val pageIndex: Int,
    val quoteText: String,
    val noteText: String = "",
    val colorHex: Long = 0xFFFFEB3B,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dictionary_lookups")
data class DictionaryLookupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val word: String,
    val contextSentence: String,
    val bookHash: String,
    val bookTitle: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val displayName: String,
    val filePath: String
)
