package com.libreread.app.ui.reader

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.libreread.app.data.BookEntity
import com.libreread.app.data.BookFormat
import com.libreread.app.data.LayoutKind
import com.libreread.app.data.OrientationLockMode
import com.libreread.app.data.ReaderSettings
import com.libreread.app.data.ReaderThemeMode
import com.libreread.app.data.ScrollNavigationMode
import com.libreread.app.data.TextAlignmentMode
import com.libreread.app.engine.DictionaryHelper
import com.libreread.app.engine.DocumentParser
import com.libreread.app.engine.ParsedDocument
import com.libreread.app.engine.PdfPageEngine
import com.libreread.app.tts.TtsController
import com.libreread.app.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    book: BookEntity,
    settings: ReaderSettings,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onSaveProgress: (page: Int, totalPages: Int, chapter: Int) -> Unit,
    onAddBookmark: (chapter: Int, page: Int, snippet: String) -> Unit,
    onAddHighlight: (chapter: Int, page: Int, quote: String, note: String, colorHex: Long) -> Unit,
    onLogDictionaryLookup: (word: String, contextSentence: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val palette = paletteFor(settings.themeMode)
    val format = remember(book.formatName) {
        runCatching { BookFormat.valueOf(book.formatName) }.getOrDefault(BookFormat.TXT)
    }

    var showMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showHighlightDialog by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var currentSearchHitIdx by remember { mutableIntStateOf(0) }
    var pdfSearchMatches by remember { mutableStateOf<List<Int>>(emptyList()) }

    var currentChapterIdx by remember(book.contentHash) { mutableIntStateOf(book.currentChapterIndex) }
    var currentPageIdx by remember(book.contentHash) { mutableIntStateOf(book.currentPage) }

    var parsedDoc by remember(book.contentHash) { mutableStateOf<ParsedDocument?>(null) }
    var pdfEngine by remember(book.contentHash) { mutableStateOf<PdfPageEngine?>(null) }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var comicBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val ttsState by TtsController.state.collectAsState()

    // Apply orientation lock & window brightness
    LaunchedEffect(settings.orientationLock, settings.brightnessLevel) {
        activity?.requestedOrientation = when (settings.orientationLock) {
            OrientationLockMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationLockMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationLockMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        activity?.window?.let { window ->
            val lp = window.attributes
            lp.screenBrightness = settings.brightnessLevel.coerceIn(0.01f, 1.0f)
            window.attributes = lp
        }
    }

    // Load document or PDF engine
    LaunchedEffect(book.contentHash, format) {
        val uri = Uri.parse(book.uriString)
        if (format.layoutKind == LayoutKind.FIXED_PDF) {
            pdfEngine = withContext(Dispatchers.IO) { PdfPageEngine(context, uri) }
        } else {
            parsedDoc = withContext(Dispatchers.IO) {
                DocumentParser.parse(context, uri, book.displayPath.substringAfterLast('/'), format)
            }
        }
    }

    DisposableEffect(book.contentHash) {
        onDispose {
            pdfEngine?.close()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Render current PDF page whenever page or PDF tools toggle changes
    LaunchedEffect(pdfEngine, currentPageIdx, settings.pdfAutoCropMargins, settings.pdfSingleColumnSplit) {
        val engine = pdfEngine ?: return@LaunchedEffect
        val total = engine.virtualPageCount(settings.pdfSingleColumnSplit).coerceAtLeast(1)
        val safePage = currentPageIdx.coerceIn(0, total - 1)
        currentPageIdx = safePage
        pdfBitmap = engine.renderPage(
            virtualPageIndex = safePage,
            targetWidthPx = 1200,
            autoCropMargins = settings.pdfAutoCropMargins,
            singleColumnSplit = settings.pdfSingleColumnSplit
        )
        onSaveProgress(safePage, total, 0)
    }

    // Render current comic archive page
    LaunchedEffect(parsedDoc, currentPageIdx) {
        val doc = parsedDoc ?: return@LaunchedEffect
        if (doc.comicEntryNames.isNotEmpty()) {
            val safe = currentPageIdx.coerceIn(0, doc.comicEntryNames.lastIndex)
            currentPageIdx = safe
            comicBitmap = withContext(Dispatchers.IO) {
                DocumentParser.loadComicPageFromZip(context, Uri.parse(book.uriString), doc.comicEntryNames[safe])
            }
            onSaveProgress(safe, doc.comicEntryNames.size, 0)
        }
    }

    // Recursive PDF page-by-page reader for TTS
    fun speakPdfFromPage(startPage: Int) {
        val engine = pdfEngine ?: return
        scope.launch {
            val found = engine.findNextPageWithText(startPage, settings.pdfSingleColumnSplit)
            if (found == null) {
                Toast.makeText(
                    context,
                    "No selectable text found on these PDF pages (this may be a scanned image PDF).",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val (pageWithText, extractedText) = found
            currentPageIdx = pageWithText
            val total = engine.virtualPageCount(settings.pdfSingleColumnSplit)
            TtsController.startReading(
                bookTitle = book.title,
                chapterText = extractedText,
                speechRate = settings.ttsSpeed,
                onChapterFinished = {
                    val nextPage = pageWithText + 1
                    if (nextPage < total) {
                        speakPdfFromPage(nextPage)
                    } else {
                        TtsController.stop()
                    }
                }
            )
        }
    }

    val startOrToggleReadAloud: () -> Unit = {
        if (ttsState.isPlaying) {
            TtsController.pause()
        } else if (format.layoutKind == LayoutKind.FIXED_PDF) {
            speakPdfFromPage(currentPageIdx)
        } else {
            val chapter = parsedDoc?.chapters?.getOrNull(currentChapterIdx)
            val text = chapter?.fullText.orEmpty()
            if (text.isBlank()) {
                Toast.makeText(context, "No readable text found in this chapter.", Toast.LENGTH_SHORT).show()
            } else {
                TtsController.startReading(
                    bookTitle = book.title,
                    chapterText = text,
                    speechRate = settings.ttsSpeed,
                    onChapterFinished = {
                        val totalChapters = parsedDoc?.chapters?.size ?: 1
                        if (currentChapterIdx + 1 < totalChapters) {
                            currentChapterIdx += 1
                            onSaveProgress(currentChapterIdx, totalChapters, currentChapterIdx)
                        }
                    }
                )
            }
        }
    }

    val ttsBarVisible = ttsState.isPlaying || ttsState.sentences.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Main Reader Content Area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { showMenu = !showMenu }
        ) {
            when {
                format.layoutKind == LayoutKind.FIXED_PDF -> {
                    FixedLayoutPageView(
                        bitmap = pdfBitmap,
                        marginDp = settings.pdfMarginDp,
                        currentPage = currentPageIdx,
                        totalPages = pdfEngine?.virtualPageCount(settings.pdfSingleColumnSplit) ?: 1,
                        bottomExtraPaddingDp = if (ttsBarVisible) 76 else 12,
                        textColor = palette.text,
                        surfaceColor = palette.surface,
                        onPrevPage = { if (currentPageIdx > 0) currentPageIdx-- },
                        onNextPage = {
                            val total = pdfEngine?.virtualPageCount(settings.pdfSingleColumnSplit) ?: 1
                            if (currentPageIdx < total - 1) currentPageIdx++
                        }
                    )
                }
                parsedDoc?.comicEntryNames?.isNotEmpty() == true -> {
                    FixedLayoutPageView(
                        bitmap = comicBitmap,
                        marginDp = 0f,
                        currentPage = currentPageIdx,
                        totalPages = parsedDoc?.comicEntryNames?.size ?: 1,
                        bottomExtraPaddingDp = if (ttsBarVisible) 76 else 12,
                        textColor = palette.text,
                        surfaceColor = palette.surface,
                        onPrevPage = { if (currentPageIdx > 0) currentPageIdx-- },
                        onNextPage = {
                            val total = parsedDoc?.comicEntryNames?.size ?: 1
                            if (currentPageIdx < total - 1) currentPageIdx++
                        }
                    )
                }
                else -> {
                    val chapters = parsedDoc?.chapters.orEmpty()
                    val chapter = chapters.getOrNull(currentChapterIdx.coerceIn(0, (chapters.size - 1).coerceAtLeast(0)))
                    val scrollState = rememberScrollState()
                    val searchHits = remember(parsedDoc, searchQuery) {
                        parsedDoc?.search(searchQuery).orEmpty()
                    }
                    val activeSentence = ttsState.sentences.getOrNull(ttsState.currentSentenceIndex)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp, vertical = 32.dp)
                    ) {
                        if (chapter != null) {
                            Text(
                                text = chapter.title,
                                color = palette.accent,
                                fontSize = (settings.fontSizeSp + 4f).sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(14.dp))

                            SelectionContainer {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    chapter.paragraphs.forEach { para ->
                                        val annotated = buildAnnotatedString {
                                            if (ttsState.isPlaying && activeSentence != null && para.contains(activeSentence)) {
                                                val idx = para.indexOf(activeSentence)
                                                append(para.substring(0, idx))
                                                withStyle(SpanStyle(background = palette.ttsHighlight)) {
                                                    append(activeSentence)
                                                }
                                                append(para.substring(idx + activeSentence.length))
                                            } else if (searchQuery.isNotBlank() && para.contains(searchQuery, ignoreCase = true)) {
                                                val idx = para.indexOf(searchQuery, ignoreCase = true)
                                                append(para.substring(0, idx))
                                                withStyle(SpanStyle(background = Color(0xFFFFD54F), color = Color.Black)) {
                                                    append(para.substring(idx, idx + searchQuery.length))
                                                }
                                                append(para.substring(idx + searchQuery.length))
                                            } else {
                                                append(para)
                                            }
                                        }
                                        Text(
                                            text = annotated,
                                            color = palette.text,
                                            fontSize = settings.fontSizeSp.sp,
                                            fontWeight = FontWeight(settings.fontWeight),
                                            lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                                            fontFamily = when (settings.fontFamilyName) {
                                                "Serif" -> FontFamily.Serif
                                                "Sans-Serif" -> FontFamily.SansSerif
                                                "Monospace" -> FontFamily.Monospace
                                                else -> FontFamily.Default
                                            },
                                            textAlign = when (settings.textAlignment) {
                                                TextAlignmentMode.JUSTIFY -> TextAlign.Justify
                                                TextAlignmentMode.CENTER -> TextAlign.Center
                                                TextAlignmentMode.LEFT -> TextAlign.Start
                                            },
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                textIndent = TextIndent(firstLine = settings.paragraphIndentDp.sp),
                                                hyphens = if (settings.hyphenationEnabled) Hyphens.Auto else Hyphens.None
                                            ),
                                            modifier = Modifier.clickable {
                                                showHighlightDialog = para
                                            }
                                        )
                                    }
                                }
                            }

                            if (chapter.footnotes.isNotEmpty()) {
                                Spacer(Modifier.height(24.dp))
                                Surface(
                                    color = palette.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            "Footnotes",
                                            color = palette.accent,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        chapter.footnotes.forEach { fn ->
                                            Text(
                                                "${fn.marker} ${fn.text}",
                                                color = palette.secondaryText,
                                                fontSize = (settings.fontSizeSp - 3f).coerceAtLeast(12f).sp
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = if (ttsBarVisible) 76.dp else 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(
                                    enabled = currentChapterIdx > 0,
                                    onClick = {
                                        currentChapterIdx--
                                        onSaveProgress(currentChapterIdx, chapters.size, currentChapterIdx)
                                    }
                                ) { Text("Previous Chapter") }
                                TextButton(
                                    enabled = currentChapterIdx < chapters.lastIndex,
                                    onClick = {
                                        currentChapterIdx++
                                        onSaveProgress(currentChapterIdx, chapters.size, currentChapterIdx)
                                    }
                                ) { Text("Next Chapter") }
                            }
                        }
                    }

                    if (searchHits.isNotEmpty() && searchQuery.isNotBlank()) {
                        Surface(
                            color = palette.surface,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 64.dp)
                                .clip(RoundedCornerShape(20.dp))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "Match ${currentSearchHitIdx + 1}/${searchHits.size}",
                                    color = palette.text,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                IconButton(onClick = {
                                    currentSearchHitIdx = (currentSearchHitIdx - 1).coerceAtLeast(0)
                                    currentChapterIdx = searchHits[currentSearchHitIdx].chapterIndex
                                }) { Icon(Icons.Default.SkipPrevious, contentDescription = "Prev Match") }
                                IconButton(onClick = {
                                    currentSearchHitIdx = (currentSearchHitIdx + 1).coerceAtMost(searchHits.lastIndex)
                                    currentChapterIdx = searchHits[currentSearchHitIdx].chapterIndex
                                }) { Icon(Icons.Default.SkipNext, contentDescription = "Next Match") }
                            }
                        }
                    }
                }
            }
        }

        // PDF Search Match Navigator
        if (format.layoutKind == LayoutKind.FIXED_PDF && pdfSearchMatches.isNotEmpty() && searchQuery.isNotBlank()) {
            Surface(
                color = palette.surface,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        "Match ${currentSearchHitIdx + 1}/${pdfSearchMatches.size} (p.${pdfSearchMatches[currentSearchHitIdx] + 1})",
                        color = palette.text,
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(onClick = {
                        currentSearchHitIdx = (currentSearchHitIdx - 1).coerceAtLeast(0)
                        currentPageIdx = pdfSearchMatches[currentSearchHitIdx]
                    }) { Icon(Icons.Default.SkipPrevious, contentDescription = "Prev Match", tint = palette.text) }
                    IconButton(onClick = {
                        currentSearchHitIdx = (currentSearchHitIdx + 1).coerceAtMost(pdfSearchMatches.lastIndex)
                        currentPageIdx = pdfSearchMatches[currentSearchHitIdx]
                    }) { Icon(Icons.Default.SkipNext, contentDescription = "Next Match", tint = palette.text) }
                }
            }
        }

        // Left-edge vertical swipe gesture for brightness (including sub-minimum screen dimmer)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(28.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val delta = -dragAmount / 800f
                        onUpdateSettings {
                            it.copy(brightnessLevel = (it.brightnessLevel + delta).coerceIn(-0.75f, 1.0f))
                        }
                    }
                }
        )

        // Sub-minimum dark dimmer overlay when brightnessLevel < 0
        if (settings.brightnessLevel < 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (-settings.brightnessLevel).coerceIn(0f, 0.75f)))
            )
        }

        // Chapter/Page Progress Bar at Bottom
        val totalUnits = when {
            format.layoutKind == LayoutKind.FIXED_PDF ->
                pdfEngine?.virtualPageCount(settings.pdfSingleColumnSplit)?.coerceAtLeast(1) ?: 1
            parsedDoc?.comicEntryNames?.isNotEmpty() == true ->
                parsedDoc?.comicEntryNames?.size?.coerceAtLeast(1) ?: 1
            else -> parsedDoc?.chapters?.size?.coerceAtLeast(1) ?: 1
        }
        val currentUnit = if (format.layoutKind == LayoutKind.REFLOWABLE) currentChapterIdx else currentPageIdx
        val progress = ((currentUnit + 1).toFloat() / totalUnits).coerceIn(0f, 1f)

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp),
            color = palette.accent
        )

        // Floating TTS Control Bar (active when reading aloud)
        if (ttsBarVisible) {
            Surface(
                color = palette.surface.copy(alpha = 0.96f),
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    IconButton(onClick = { TtsController.previousSentence() }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = palette.text)
                    }
                    IconButton(onClick = { TtsController.togglePlayPause() }) {
                        Icon(
                            if (ttsState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = palette.accent
                        )
                    }
                    IconButton(onClick = { TtsController.nextSentence() }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = palette.text)
                    }
                    Text(
                        "${"%.1f".format(ttsState.speechRate)}x",
                        color = palette.text,
                        modifier = Modifier
                            .clickable {
                                val nextRate = if (ttsState.speechRate >= 2.0f) 0.75f else ttsState.speechRate + 0.25f
                                TtsController.setSpeechRate(nextRate)
                                onUpdateSettings { it.copy(ttsSpeed = nextRate) }
                            }
                            .padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = { TtsController.stop() }) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop TTS", tint = palette.text)
                    }
                }
            }
        }

        // Top Overlay Menu (toggled by center screen tap)
        if (showMenu) {
            Surface(
                color = palette.surface.copy(alpha = 0.96f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.text)
                    }
                    Text(
                        book.title,
                        color = palette.text,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = startOrToggleReadAloud) {
                        Icon(
                            Icons.Default.Headphones,
                            contentDescription = "Read Aloud (TTS)",
                            tint = if (ttsState.isPlaying) palette.accent else palette.text
                        )
                    }
                    IconButton(onClick = { showSearchDialog = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Search in Book", tint = palette.text)
                    }
                    IconButton(onClick = { showStyleSheet = true }) {
                        Icon(Icons.Default.TextFields, contentDescription = "Theme & Typography", tint = palette.text)
                    }
                    if (format.layoutKind == LayoutKind.FIXED_PDF) {
                        IconButton(onClick = {
                            onUpdateSettings { it.copy(pdfAutoCropMargins = !it.pdfAutoCropMargins) }
                        }) {
                            Icon(
                                Icons.Default.Crop,
                                contentDescription = "Auto Margin Crop",
                                tint = if (settings.pdfAutoCropMargins) palette.accent else palette.secondaryText
                            )
                        }
                        IconButton(onClick = {
                            onUpdateSettings { it.copy(pdfSingleColumnSplit = !it.pdfSingleColumnSplit) }
                        }) {
                            Icon(
                                Icons.Default.ViewColumn,
                                contentDescription = "Single-Column Spread Split",
                                tint = if (settings.pdfSingleColumnSplit) palette.accent else palette.secondaryText
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = palette.text)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Read aloud (Background TTS)") },
                                onClick = {
                                    showOverflowMenu = false
                                    startOrToggleReadAloud()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add Bookmark") },
                                leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onAddBookmark(currentChapterIdx, currentPageIdx, "Page ${currentUnit + 1}")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Scroll Mode: ${settings.scrollMode.label}") },
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            scrollMode = if (it.scrollMode == ScrollNavigationMode.VERTICAL_SCROLL)
                                                ScrollNavigationMode.HORIZONTAL_FLIP else ScrollNavigationMode.VERTICAL_SCROLL
                                        )
                                    }
                                    showOverflowMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Orientation: ${settings.orientationLock.label}") },
                                onClick = {
                                    val modes = OrientationLockMode.entries
                                    val next = modes[(modes.indexOf(settings.orientationLock) + 1) % modes.size]
                                    onUpdateSettings { it.copy(orientationLock = next) }
                                    showOverflowMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Typography & 5 Color Themes Bottom Sheet
    if (showStyleSheet) {
        ModalBottomSheet(onDismissRequest = { showStyleSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Color Themes", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(ReaderThemeMode.entries) { _, mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Font Family (Supports Hindi, Urdu/Arabic, Chinese system scripts)", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(listOf("System Default", "Serif", "Sans-Serif", "Monospace")) { _, name ->
                        FilterChip(
                            selected = settings.fontFamilyName == name,
                            onClick = { onUpdateSettings { it.copy(fontFamilyName = name) } },
                            label = { Text(name) }
                        )
                    }
                }

                Text("Font Size: ${settings.fontSizeSp.toInt()} sp")
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = { size -> onUpdateSettings { it.copy(fontSizeSp = size) } },
                    valueRange = 12f..34f
                )

                Text("Line Spacing: ${"%.1f".format(settings.lineHeightMultiplier)}x")
                Slider(
                    value = settings.lineHeightMultiplier,
                    onValueChange = { lh -> onUpdateSettings { it.copy(lineHeightMultiplier = lh) } },
                    valueRange = 1.1f..2.2f
                )

                Text("Brightness (Drag below 0 for ultra-dim night overlay)")
                Slider(
                    value = settings.brightnessLevel,
                    onValueChange = { b -> onUpdateSettings { it.copy(brightnessLevel = b) } },
                    valueRange = -0.75f..1.0f
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // In-Book Search Dialog (supports both Reflowable & PDF)
    if (showSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Search Inside Book") },
            text = {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it; currentSearchHitIdx = 0 },
                    label = { Text("Keyword") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSearchDialog = false
                    if (format.layoutKind == LayoutKind.FIXED_PDF && searchQuery.isNotBlank()) {
                        scope.launch {
                            val matches = pdfEngine?.searchPages(searchQuery, settings.pdfSingleColumnSplit).orEmpty()
                            pdfSearchMatches = matches
                            if (matches.isNotEmpty()) {
                                currentSearchHitIdx = 0
                                currentPageIdx = matches.first()
                            } else {
                                Toast.makeText(context, "No matches found in PDF", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text("Search") }
            },
            dismissButton = {
                TextButton(onClick = {
                    searchQuery = ""
                    pdfSearchMatches = emptyList()
                    showSearchDialog = false
                }) { Text("Clear") }
            }
        )
    }

    // Highlight / Personal Note / Offline Dictionary Dialog
    showHighlightDialog?.let { selectedPassage ->
        var noteText by remember { mutableStateOf("") }
        var selectedColor by remember { mutableStateOf(0xFFFFEB3B) }
        val colors = listOf(0xFFFFEB3B, 0xFFA5D6A7, 0xFF90CAF9, 0xFFF48FB1, 0xFFFFCC80)

        AlertDialog(
            onDismissRequest = { showHighlightDialog = null },
            title = { Text("Study Tools") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedPassage.take(140), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(hex))
                                    .clickable { selectedColor = hex }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Personal study note (optional)") }
                    )
                    TextButton(onClick = {
                        val firstWord = selectedPassage.trim().substringBefore(' ')
                        onLogDictionaryLookup(firstWord, selectedPassage.take(120))
                        DictionaryHelper.lookupOrTranslate(context, selectedPassage.take(200))
                    }) {
                        Icon(Icons.Default.Translate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Offline Dictionary / Translate")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddHighlight(currentChapterIdx, currentPageIdx, selectedPassage.take(280), noteText, selectedColor)
                    showHighlightDialog = null
                }) { Text("Save Highlight") }
            },
            dismissButton = {
                TextButton(onClick = { showHighlightDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun FixedLayoutPageView(
    bitmap: Bitmap?,
    marginDp: Float,
    currentPage: Int,
    totalPages: Int,
    bottomExtraPaddingDp: Int,
    textColor: Color,
    surfaceColor: Color,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit
) {
    var scale by remember(currentPage) { mutableFloatStateOf(1f) }
    var offsetX by remember(currentPage) { mutableFloatStateOf(0f) }
    var offsetY by remember(currentPage) { mutableFloatStateOf(0f) }
    var totalDragX by remember { mutableFloatStateOf(0f) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        if (scale > 1f) {
            offsetX += panChange.x
            offsetY += panChange.y
        } else {
            offsetX = 0f
            offsetY = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(currentPage, totalPages, scale) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDragX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        if (scale <= 1.05f) {
                            totalDragX += dragAmount
                        }
                    },
                    onDragEnd = {
                        if (scale <= 1.05f) {
                            if (totalDragX < -100f) onNextPage()
                            else if (totalDragX > 100f) onPrevPage()
                        }
                        totalDragX = 0f
                    }
                )
            }
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Page ${currentPage + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(marginDp.dp)
                    .transformable(transformState)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Rendering page ${currentPage + 1}...", color = textColor)
            }
        }

        // Page Navigation Pill (positioned cleanly above TTS bar)
        Surface(
            color = surfaceColor.copy(alpha = 0.88f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomExtraPaddingDp.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                TextButton(enabled = currentPage > 0, onClick = onPrevPage) { Text("Prev") }
                Text(
                    "Page ${currentPage + 1} / ${totalPages.coerceAtLeast(1)}",
                    color = textColor,
                    style = MaterialTheme.typography.labelLarge
                )
                TextButton(enabled = currentPage < totalPages - 1, onClick = onNextPage) { Text("Next") }
            }
        }
    }
}
