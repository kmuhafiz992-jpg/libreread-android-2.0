package com.libreread.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM books ORDER BY lastReadTimestamp DESC, title ASC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE contentHash = :hash LIMIT 1")
    suspend fun getBookByHash(hash: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query(
        "UPDATE books SET currentPage = :page, totalPages = :totalPages, " +
            "currentChapterIndex = :chapter, scrollOffset = :scrollOffset, " +
            "lastReadTimestamp = :timestamp, readingStatus = :status WHERE contentHash = :hash"
    )
    suspend fun updateReadingProgress(
        hash: String,
        page: Int,
        totalPages: Int,
        chapter: Int,
        scrollOffset: Int,
        timestamp: Long,
        status: String
    )

    @Query("UPDATE books SET isFavorite = :favorite WHERE contentHash = :hash")
    suspend fun setFavorite(hash: String, favorite: Boolean)

    @Query("UPDATE books SET readingStatus = :status WHERE contentHash = :hash")
    suspend fun setReadingStatus(hash: String, status: String)

    @Query("UPDATE books SET reviewText = :review, rating = :rating WHERE contentHash = :hash")
    suspend fun updateReview(hash: String, review: String, rating: Int)

    // Collections (many-to-many)
    @Query("SELECT * FROM collections ORDER BY name ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookToCollection(crossRef: BookCollectionCrossRef)

    @Delete
    suspend fun removeBookFromCollection(crossRef: BookCollectionCrossRef)

    @Query(
        "SELECT b.* FROM books b INNER JOIN book_collection_cross_ref c " +
            "ON b.contentHash = c.contentHash WHERE c.collectionId = :collectionId"
    )
    fun observeBooksInCollection(collectionId: Long): Flow<List<BookEntity>>

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE contentHash = :hash ORDER BY createdAt DESC")
    fun observeBookmarks(hash: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    // Highlights & Notes (per book + Unified Hub)
    @Query("SELECT * FROM highlights_notes WHERE contentHash = :hash ORDER BY createdAt DESC")
    fun observeHighlightsForBook(hash: String): Flow<List<HighlightNoteEntity>>

    @Query("SELECT * FROM highlights_notes ORDER BY createdAt DESC")
    fun observeAllHighlights(): Flow<List<HighlightNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightNoteEntity)

    @Delete
    suspend fun deleteHighlight(highlight: HighlightNoteEntity)

    // Unified Dictionary Hub
    @Query("SELECT * FROM dictionary_lookups ORDER BY createdAt DESC")
    fun observeDictionaryLookups(): Flow<List<DictionaryLookupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDictionaryLookup(lookup: DictionaryLookupEntity)

    // Custom Fonts (.ttf / .otf)
    @Query("SELECT * FROM custom_fonts ORDER BY displayName ASC")
    fun observeCustomFonts(): Flow<List<CustomFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomFont(font: CustomFontEntity)
}
