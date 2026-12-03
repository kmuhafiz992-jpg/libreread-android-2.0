package com.libreread.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.libreread.app.data.BookEntity
import com.libreread.app.data.BookmarkEntity
import com.libreread.app.data.CollectionEntity
import com.libreread.app.data.DictionaryLookupEntity
import com.libreread.app.data.HighlightNoteEntity
import com.libreread.app.data.ReadingStatus
import com.libreread.app.engine.StorageScanner
import com.libreread.app.ui.hubs.QuotesDictionaryHubScreen
import com.libreread.app.ui.library.LibraryScreen
import com.libreread.app.ui.reader.ReaderScreen
import com.libreread.app.ui.reader.SplitScreenReader
import kotlinx.coroutines.launch

private sealed interface ScreenRoute {
    data object Library : ScreenRoute
    data class Reader(val book: BookEntity) : ScreenRoute
    data class SplitReader(val primary: BookEntity, val secondary: BookEntity) : ScreenRoute
    data object Hubs : ScreenRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as LibreReadApplication
        val dao = app.database.libraryDao()
        val prefs = app.preferences

        setContent {
            MaterialTheme {
                Surface {
                    val scope = rememberCoroutineScope()
                    val books by dao.observeAllBooks().collectAsState(initial = emptyList())
                    val collections by dao.observeCollections().collectAsState(initial = emptyList())
                    val highlights by dao.observeAllHighlights().collectAsState(initial = emptyList())
                    val lookups by dao.observeDictionaryLookups().collectAsState(initial = emptyList())
                    val settings by prefs.settings.collectAsState()

                    var currentScreen by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Library) }
                    val activeBookHashes = remember { mutableStateListOf<String>() }

                    fun openBook(book: BookEntity) {
                        if (book.contentHash !in activeBookHashes) {
                            activeBookHashes.add(0, book.contentHash)
                        }
                        currentScreen = ScreenRoute.Reader(book)
                    }

                    // Handle "Open with LibreRead" external file intents
                    LaunchedEffect(intent?.data) {
                        val incomingUri: Uri? = intent?.data
                        if (incomingUri != null) {
                            val indexed = StorageScanner.indexSingleUri(this@MainActivity, incomingUri, dao)
                            if (indexed != null) openBook(indexed)
                        }
                    }

                    val folderPicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree()
                    ) { treeUri ->
                        if (treeUri != null) {
                            runCatching {
                                contentResolver.takePersistableUriPermission(
                                    treeUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                            scope.launch {
                                val count = StorageScanner.scanDocumentTree(this@MainActivity, treeUri, dao)
                                Toast.makeText(this@MainActivity, "Indexed $count offline files", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    val singleFilePicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            runCatching {
                                contentResolver.takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                            scope.launch {
                                val book = StorageScanner.indexSingleUri(this@MainActivity, uri, dao)
                                if (book != null) openBook(book)
                            }
                        }
                    }

                    when (val route = currentScreen) {
                        ScreenRoute.Library -> LibraryScreen(
                            books = books,
                            collections = collections,
                            activeBookHashes = activeBookHashes,
                            settings = settings,
                            onOpenBook = ::openBook,
                            onOpenSplitScreen = { a, b -> currentScreen = ScreenRoute.SplitReader(a, b) },
                            onToggleFavorite = { book ->
                                scope.launch { dao.setFavorite(book.contentHash, !book.isFavorite) }
                            },
                            onScanStorage = {
                                scope.launch {
                                    val count = StorageScanner.scanDefaultStorageFolders(dao)
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Found $count books in local storage",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onPickFolder = { folderPicker.launch(null) },
                            onPickSingleFile = { singleFilePicker.launch(arrayOf("*/*")) },
                            onOpenHubs = { currentScreen = ScreenRoute.Hubs },
                            onCreateCollection = { name ->
                                scope.launch { dao.insertCollection(CollectionEntity(name = name)) }
                            },
                            onToggleGridView = { prefs.update { it.copy(isGridView = !it.isGridView) } },
                            onSelectSortOrder = { order -> prefs.update { it.copy(sortOrder = order) } }
                        )

                        is ScreenRoute.Reader -> ReaderScreen(
                            book = route.book,
                            settings = settings,
                            onUpdateSettings = { prefs.update(it) },
                            onSaveProgress = { page, total, chapter ->
                                scope.launch {
                                    dao.updateReadingProgress(
                                        hash = route.book.contentHash,
                                        page = page,
                                        totalPages = total,
                                        chapter = chapter,
                                        scrollOffset = 0,
                                        timestamp = System.currentTimeMillis(),
                                        status = if (page >= total - 1 && total > 1)
                                            ReadingStatus.HAVE_READ.name else ReadingStatus.READING.name
                                    )
                                }
                            },
                            onAddBookmark = { ch, p, snippet ->
                                scope.launch {
                                    dao.insertBookmark(
                                        BookmarkEntity(
                                            contentHash = route.book.contentHash,
                                            chapterIndex = ch,
                                            pageIndex = p,
                                            snippet = snippet
                                        )
                                    )
                                    Toast.makeText(this@MainActivity, "Bookmark saved", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAddHighlight = { ch, p, quote, note, color ->
                                scope.launch {
                                    dao.insertHighlight(
                                        HighlightNoteEntity(
                                            contentHash = route.book.contentHash,
                                            bookTitle = route.book.title,
                                            chapterIndex = ch,
                                            pageIndex = p,
                                            quoteText = quote,
                                            noteText = note,
                                            colorHex = color
                                        )
                                    )
                                    Toast.makeText(this@MainActivity, "Highlight saved to Hub", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onLogDictionaryLookup = { word, ctx ->
                                scope.launch {
                                    dao.insertDictionaryLookup(
                                        DictionaryLookupEntity(
                                            word = word,
                                            contextSentence = ctx,
                                            bookHash = route.book.contentHash,
                                            bookTitle = route.book.title
                                        )
                                    )
                                }
                            },
                            onBack = { currentScreen = ScreenRoute.Library }
                        )

                        is ScreenRoute.SplitReader -> SplitScreenReader(
                            primaryBook = route.primary,
                            secondaryBook = route.secondary,
                            settings = settings,
                            onUpdateSettings = { prefs.update(it) },
                            onSaveProgress = { b, page, total, ch ->
                                scope.launch {
                                    dao.updateReadingProgress(
                                        hash = b.contentHash,
                                        page = page,
                                        totalPages = total,
                                        chapter = ch,
                                        scrollOffset = 0,
                                        timestamp = System.currentTimeMillis(),
                                        status = ReadingStatus.READING.name
                                    )
                                }
                            },
                            onAddBookmark = { b, ch, p, snippet ->
                                scope.launch {
                                    dao.insertBookmark(BookmarkEntity(contentHash = b.contentHash, chapterIndex = ch, pageIndex = p, snippet = snippet))
                                }
                            },
                            onAddHighlight = { b, ch, p, q, n, col ->
                                scope.launch {
                                    dao.insertHighlight(
                                        HighlightNoteEntity(
                                            contentHash = b.contentHash,
                                            bookTitle = b.title,
                                            chapterIndex = ch,
                                            pageIndex = p,
                                            quoteText = q,
                                            noteText = n,
                                            colorHex = col
                                        )
                                    )
                                }
                            },
                            onLogDictionaryLookup = { b, w, ctx ->
                                scope.launch {
                                    dao.insertDictionaryLookup(
                                        DictionaryLookupEntity(
                                            word = w,
                                            contextSentence = ctx,
                                            bookHash = b.contentHash,
                                            bookTitle = b.title
                                        )
                                    )
                                }
                            },
                            onBack = { currentScreen = ScreenRoute.Library }
                        )

                        ScreenRoute.Hubs -> QuotesDictionaryHubScreen(
                            highlights = highlights,
                            dictionaryLookups = lookups,
                            onBack = { currentScreen = ScreenRoute.Library }
                        )
                    }
                }
            }
        }
    }
}
