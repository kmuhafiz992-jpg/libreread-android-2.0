package com.libreread.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline PDF rendering & text-extraction engine.
 * - Renders pages with Android PdfRenderer (with margin auto-cropping & single-column spread split)
 * - Extracts real selectable/readable text per page offline via PDFBox-Android for TTS & Search
 */
class PdfPageEngine(context: Context, private val uri: Uri) : AutoCloseable {
    private val appContext = context.applicationContext
    private val pfd: ParcelFileDescriptor? = appContext.contentResolver.openFileDescriptor(uri, "r")
    private val renderer: PdfRenderer? = pfd?.let { PdfRenderer(it) }
    private val renderMutex = Mutex()
    private val textMutex = Mutex()
    private var pdDocument: PDDocument? = null
    private val pageTextCache = mutableMapOf<Int, String>()

    init {
        runCatching { PDFBoxResourceLoader.init(appContext) }
    }

    val physicalPageCount: Int
        get() = renderer?.pageCount ?: 0

    fun virtualPageCount(singleColumnSplit: Boolean): Int =
        if (singleColumnSplit) physicalPageCount * 2 else physicalPageCount

    suspend fun extractPageText(virtualPageIndex: Int, singleColumnSplit: Boolean): String =
        withContext(Dispatchers.IO) {
            textMutex.withLock {
                val physicalIdx = if (singleColumnSplit) virtualPageIndex / 2 else virtualPageIndex
                if (physicalIdx !in 0 until physicalPageCount) return@withLock ""
                pageTextCache[physicalIdx]?.let { return@withLock it }

                val doc = pdDocument ?: runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { PDDocument.load(it) }
                }.getOrNull()?.also { pdDocument = it } ?: return@withLock ""

                val extracted = runCatching {
                    val stripper = PDFTextStripper().apply {
                        startPage = physicalIdx + 1
                        endPage = physicalIdx + 1
                    }
                    stripper.getText(doc).trim()
                }.getOrDefault("")

                pageTextCache[physicalIdx] = extracted
                extracted
            }
        }

    suspend fun findNextPageWithText(startVirtualPage: Int, singleColumnSplit: Boolean): Pair<Int, String>? {
        val total = virtualPageCount(singleColumnSplit)
        for (page in startVirtualPage until total) {
            val text = extractPageText(page, singleColumnSplit)
            if (text.length >= 20) return page to text
        }
        return null
    }

    suspend fun searchPages(query: String, singleColumnSplit: Boolean): List<Int> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val matches = mutableListOf<Int>()
            val total = virtualPageCount(singleColumnSplit)
            for (i in 0 until total) {
                val text = extractPageText(i, singleColumnSplit)
                if (text.contains(query, ignoreCase = true)) {
                    matches.add(i)
                }
            }
            matches
        }

    suspend fun renderPage(
        virtualPageIndex: Int,
        targetWidthPx: Int,
        autoCropMargins: Boolean,
        singleColumnSplit: Boolean
    ): Bitmap? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val pdf = renderer ?: return@withLock null
            val physicalIdx = if (singleColumnSplit) virtualPageIndex / 2 else virtualPageIndex
            val isRightHalf = singleColumnSplit && (virtualPageIndex % 2 == 1)
            if (physicalIdx !in 0 until pdf.pageCount) return@withLock null

            pdf.openPage(physicalIdx).use { page ->
                val renderScale = (targetWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 3f)
                val fullW = (page.width * renderScale).toInt().coerceAtLeast(1)
                val fullH = (page.height * renderScale).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(fullW, fullH, Bitmap.Config.ARGB_8888)
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                val halfBitmap = if (singleColumnSplit && fullW >= 2) {
                    val halfW = fullW / 2
                    val startX = if (isRightHalf) halfW else 0
                    val sliceW = if (isRightHalf) fullW - halfW else halfW
                    val cropped = Bitmap.createBitmap(bitmap, startX, 0, sliceW, fullH)
                    bitmap.recycle()
                    cropped
                } else {
                    bitmap
                }

                if (autoCropMargins) {
                    cropWhiteMargins(halfBitmap)
                } else {
                    halfBitmap
                }
            }
        }
    }

    suspend fun renderThumbnail(physicalPageIndex: Int, thumbWidthPx: Int = 180): Bitmap? =
        renderPage(
            virtualPageIndex = physicalPageIndex,
            targetWidthPx = thumbWidthPx,
            autoCropMargins = false,
            singleColumnSplit = false
        )

    private fun cropWhiteMargins(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val step = 4
        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0

        for (y in 0 until h step step) {
            for (x in 0 until w step step) {
                val pixel = src.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                if (r < 245 || g < 245 || b < 245) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (minX >= maxX || minY >= maxY) return src
        val pad = 12
        val left = (minX - pad).coerceAtLeast(0)
        val top = (minY - pad).coerceAtLeast(0)
        val right = (maxX + pad).coerceAtMost(w)
        val bottom = (maxY + pad).coerceAtMost(h)
        val cropW = (right - left).coerceAtLeast(1)
        val cropH = (bottom - top).coerceAtLeast(1)
        if (cropW >= w - 16 && cropH >= h - 16) return src

        val cropped = Bitmap.createBitmap(src, left, top, cropW, cropH)
        src.recycle()
        return cropped
    }

    override fun close() {
        runCatching { pdDocument?.close() }
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
    }
}
