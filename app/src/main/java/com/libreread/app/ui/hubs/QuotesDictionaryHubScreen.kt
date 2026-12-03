package com.libreread.app.ui.hubs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.libreread.app.data.DictionaryLookupEntity
import com.libreread.app.data.HighlightNoteEntity

/**
 * Unified Quotes, Notes & Dictionary Hub gathering every highlight, note,
 * and looked-up dictionary word across all books into one searchable place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotesDictionaryHubScreen(
    highlights: List<HighlightNoteEntity>,
    dictionaryLookups: List<DictionaryLookupEntity>,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quotes & Dictionary Hub") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Quotes & Notes (${highlights.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Dictionary (${dictionaryLookups.size})") }
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                placeholder = { Text("Search across all books...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )

            if (selectedTab == 0) {
                val filtered = highlights.filter {
                    query.isBlank() ||
                        it.quoteText.contains(query, ignoreCase = true) ||
                        it.noteText.contains(query, ignoreCase = true) ||
                        it.bookTitle.contains(query, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(54.dp)
                                        .background(Color(item.colorHex))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(item.bookTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    Text(item.quoteText, style = MaterialTheme.typography.bodyMedium)
                                    if (item.noteText.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Note: ${item.noteText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val filtered = dictionaryLookups.filter {
                    query.isBlank() ||
                        it.word.contains(query, ignoreCase = true) ||
                        it.contextSentence.contains(query, ignoreCase = true) ||
                        it.bookTitle.contains(query, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(item.word, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(item.contextSentence, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    item.bookTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
