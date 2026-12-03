package com.libreread.app.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.libreread.app.data.BookEntity
import com.libreread.app.data.ReaderSettings

/**
 * Multi-Document Split-Screen Reader:
 * Opens two documents simultaneously (e.g., an EPUB alongside a PDF or Word doc)
 * side-by-side in landscape or stacked top/bottom in portrait.
 */
@Composable
fun SplitScreenReader(
    primaryBook: BookEntity,
    secondaryBook: BookEntity,
    settings: ReaderSettings,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onSaveProgress: (BookEntity, Int, Int, Int) -> Unit,
    onAddBookmark: (BookEntity, Int, Int, String) -> Unit,
    onAddHighlight: (BookEntity, Int, Int, String, String, Long) -> Unit,
    onLogDictionaryLookup: (BookEntity, String, String) -> Unit,
    onBack: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    if (isLandscape) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ReaderScreen(
                    book = primaryBook,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onSaveProgress = { p, t, c -> onSaveProgress(primaryBook, p, t, c) },
                    onAddBookmark = { c, p, s -> onAddBookmark(primaryBook, c, p, s) },
                    onAddHighlight = { c, p, q, n, col -> onAddHighlight(primaryBook, c, p, q, n, col) },
                    onLogDictionaryLookup = { w, ctx -> onLogDictionaryLookup(primaryBook, w, ctx) },
                    onBack = onBack
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ReaderScreen(
                    book = secondaryBook,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onSaveProgress = { p, t, c -> onSaveProgress(secondaryBook, p, t, c) },
                    onAddBookmark = { c, p, s -> onAddBookmark(secondaryBook, c, p, s) },
                    onAddHighlight = { c, p, q, n, col -> onAddHighlight(secondaryBook, c, p, q, n, col) },
                    onLogDictionaryLookup = { w, ctx -> onLogDictionaryLookup(secondaryBook, w, ctx) },
                    onBack = onBack
                )
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ReaderScreen(
                    book = primaryBook,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onSaveProgress = { p, t, c -> onSaveProgress(primaryBook, p, t, c) },
                    onAddBookmark = { c, p, s -> onAddBookmark(primaryBook, c, p, s) },
                    onAddHighlight = { c, p, q, n, col -> onAddHighlight(primaryBook, c, p, q, n, col) },
                    onLogDictionaryLookup = { w, ctx -> onLogDictionaryLookup(primaryBook, w, ctx) },
                    onBack = onBack
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ReaderScreen(
                    book = secondaryBook,
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                    onSaveProgress = { p, t, c -> onSaveProgress(secondaryBook, p, t, c) },
                    onAddBookmark = { c, p, s -> onAddBookmark(secondaryBook, c, p, s) },
                    onAddHighlight = { c, p, q, n, col -> onAddHighlight(secondaryBook, c, p, q, n, col) },
                    onLogDictionaryLookup = { w, ctx -> onLogDictionaryLookup(secondaryBook, w, ctx) },
                    onBack = onBack
                )
            }
        }
    }
}
