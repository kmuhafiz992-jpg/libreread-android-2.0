package com.libreread.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        CollectionEntity::class,
        BookCollectionCrossRef::class,
        BookmarkEntity::class,
        HighlightNoteEntity::class,
        DictionaryLookupEntity::class,
        CustomFontEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LibreReadDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: LibreReadDatabase? = null

        fun getInstance(context: Context): LibreReadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LibreReadDatabase::class.java,
                    "libreread_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
