package com.libreread.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.libreread.app.data.BookEntity
import com.libreread.app.data.CollectionEntity
import com.libreread.app.data.LibrarySortOrder
import com.libreread.app.data.ReaderSettings
import com.libreread.app.data.ReadingStatus

enum class ShelfFilter(val label: String) {
    ALL("All Books"),
    READING("Reading Now"),
    FAVORITES("Favorites"),
    TO_READ("To Read"),
    HAVE_READ("Have Read")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    books: List<BookEntity>,
    collections: List<CollectionEntity>,
    activeBookHashes: List<String>,
    settings: ReaderSettings,
    onOpenBook: (BookEntity) -> Unit,
    onOpenSplitScreen: (BookEntity, BookEntity) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onScanStorage: () -> Unit,
    onPickFolder: () -> Unit,
    onPickSingleFile: () -> Unit,
    onOpenHubs: () -> Unit,
    onCreateCollection: (String) -> Unit,
    onToggleGridView: () -> Unit,
    onSelectSortOrder: (LibrarySortOrder) -> Unit
) {
    var selectedShelf by remember { mutableStateOf(ShelfFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }

    val filteredBooks = remember(books, selectedShelf, searchQuery, settings.sortOrder) {
        val base = books.filter { book ->
            val shelfMatch = when (selectedShelf) {
                ShelfFilter.ALL -> true
                ShelfFilter.READING -> book.readingStatus == ReadingStatus.READING.name
                ShelfFilter.FAVORITES -> book.isFavorite
                ShelfFilter.TO_READ -> book.readingStatus == ReadingStatus.TO_READ.name
                ShelfFilter.HAVE_READ -> book.readingStatus == ReadingStatus.HAVE_READ.name
            }
            val queryMatch = searchQuery.isBlank() ||
                book.title.contains(searchQuery, ignoreCase = true) ||
                book.author.contains(searchQuery, ignoreCase = true) ||
                book.formatName.contains(searchQuery, ignoreCase = true)
            shelfMatch && queryMatch
        }
        when (settings.sortOrder) {
            LibrarySortOrder.LAST_READ -> base.sortedByDescending { it.lastReadTimestamp }
            LibrarySortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySortOrder.AUTHOR -> base.sortedBy { it.author.lowercase() }
            LibrarySortOrder.SERIES -> base.sortedBy { it.series.lowercase() }
            LibrarySortOrder.FORMAT -> base.sortedBy { it.formatName }
            LibrarySortOrder.FILE_SIZE -> base.sortedByDescending { it.fileSizeBytes }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LibreRead", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                actions = {
                    if (books.size >= 2) {
                        IconButton(onClick = { onOpenSplitScreen(books[0], books[1]) }) {
                            Icon(Icons.Default.Splitscreen, contentDescription = "Split-Screen Reader")
                        }
                    }
                    IconButton(onClick = onOpenHubs) {
                        Icon(Icons.Default.Bookmark, contentDescription = "Quotes & Dictionary Hub")
                    }
                    IconButton(onClick = onToggleGridView) {
                        Icon(
                            if (settings.isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle Grid/List"
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, contentDescription = "Sort Books")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            LibrarySortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.name.replace('_', ' ')) },
                                    onClick = {
                                        onSelectSortOrder(order)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onScanStorage) {
                        Icon(Icons.Default.Refresh, contentDescription = "Scan Device Storage")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onPickSingleFile) {
                Icon(Icons.Default.Add, contentDescription = "Open File")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search title, author, or format...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            // Shelf filter chips + Folder scanner + Collections
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShelfFilter.entries) { shelf ->
                    FilterChip(
                        selected = selectedShelf == shelf,
                        onClick = { selectedShelf = shelf },
                        label = { Text(shelf.label) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onPickFolder,
                        label = { Text("Scan Folder / SD") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { showNewCollectionDialog = true },
                        label = { Text("New Collection (${collections.size})") },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            if (activeBookHashes.isNotEmpty()) {
                val activeBooks = books.filter { it.contentHash in activeBookHashes }
                if (activeBooks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeBooks) { active ->
                            AssistChip(
                                onClick = { onOpenBook(active) },
                                label = { Text("Active: ${active.title.take(18)}") },
                                leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredBooks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No books found offline yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Tap '+' to open a PDF/EPUB/DOCX/CBZ or tap 'Scan Folder / SD' to index your storage without copying files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (settings.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredBooks, key = { it.contentHash }) { book ->
                        BookGridCard(book, onOpenBook, onToggleFavorite)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredBooks, key = { it.contentHash }) { book ->
                        BookListRow(book, onOpenBook, onToggleFavorite)
                    }
                }
            }
        }
    }

    if (showNewCollectionDialog) {
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("Create Collection") },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text("Collection Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newCollectionName.isNotBlank()) {
                        onCreateCollection(newCollectionName.trim())
                        newCollectionName = ""
                    }
                    showNewCollectionDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BookListRow(
    book: BookEntity,
    onOpenBook: (BookEntity) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenBook(book) },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp, 64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1E3A5F)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    book.formatName,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    book.author,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { book.progressPercent },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${(book.progressPercent * 100).toInt()}% • ${formatSize(book.fileSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (book.hasDuplicates) {
                        Text(
                            "Duplicate detected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            IconButton(onClick = { onToggleFavorite(book) }) {
                Icon(
                    if (book.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (book.isFavorite) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BookGridCard(
    book: BookEntity,
    onOpenBook: (BookEntity) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenBook(book) }
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2B4C7E)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    book.formatName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${(book.progressPercent * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                IconButton(onClick = { onToggleFavorite(book) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (book.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "Local"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) "%.1f MB".format(mb) else "%.0f KB".format(kb)
}
