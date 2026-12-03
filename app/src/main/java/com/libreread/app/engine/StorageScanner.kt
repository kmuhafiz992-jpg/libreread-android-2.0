package com.libreread.app.engine

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import com.libreread.app.data.BookEntity
import com.libreread.app.data.BookFormat
import com.libreread.app.data.FileFingerprint
import com.libreread.app.data.LibraryDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Auto-detects books across device storage, SD cards, and SAF-granted folders
 * without duplicating files into a proprietary directory.
 * Automatically links moved/renamed files back to their saved reading progress
 * and detects duplicates via SHA-256 content fingerprints.
 */
object StorageScanner {

    suspend fun scanDocumentTree(context: Context, treeUri: Uri, dao: LibraryDao): Int =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
            var indexedCount = 0
            traverseDocumentFile(context, root, dao) { indexedCount++ }
            indexedCount
        }

    suspend fun scanDefaultStorageFolders(dao: LibraryDao): Int = withContext(Dispatchers.IO) {
        val roots = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            File(Environment.getExternalStorageDirectory(), "Books"),
            File(Environment.getExternalStorageDirectory(), "eBooks")
        ).filter { it.exists() && it.canRead() }

        var indexedCount = 0
        roots.forEach { dir ->
            dir.walkTopDown()
                .onEnter { !it.name.startsWith(".") && it.name != "Android" }
                .filter { it.isFile }
                .forEach { file ->
                    val format = BookFormat.fromFileName(file.name) ?: return@forEach
                    val hash = runCatching { FileFingerprint.computeForFile(file) }.getOrNull()
                        ?: return@forEach
                    upsertBookByFingerprint(
                        dao = dao,
                        hash = hash,
                        uriString = Uri.fromFile(file).toString(),
                        displayPath = file.absolutePath,
                        fileName = file.name,
                        format = format,
                        sizeBytes = file.length()
                    )
                    indexedCount++
                }
        }
        indexedCount
    }

    suspend fun indexSingleUri(context: Context, uri: Uri, dao: LibraryDao): BookEntity? =
        withContext(Dispatchers.IO) {
            val doc = DocumentFile.fromSingleUri(context, uri)
            val name = doc?.name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled.pdf"
            val format = BookFormat.fromFileName(name) ?: BookFormat.PDF
            val size = doc?.length() ?: -1L
            val hash = FileFingerprint.computeForUri(context.contentResolver, uri, size)
            upsertBookByFingerprint(
                dao = dao,
                hash = hash,
                uriString = uri.toString(),
                displayPath = name,
                fileName = name,
                format = format,
                sizeBytes = size.coerceAtLeast(0L)
            )
            dao.getBookByHash(hash)
        }

    private suspend fun traverseDocumentFile(
        context: Context,
        dir: DocumentFile,
        dao: LibraryDao,
        onIndexed: () -> Unit
    ) {
        dir.listFiles().forEach { child ->
            val name = child.name ?: return@forEach
            if (name.startsWith(".")) return@forEach
            if (child.isDirectory) {
                traverseDocumentFile(context, child, dao, onIndexed)
            } else if (child.isFile) {
                val format = BookFormat.fromFileName(name) ?: return@forEach
                val size = child.length()
                val hash = runCatching {
                    FileFingerprint.computeForUri(context.contentResolver, child.uri, size)
                }.getOrNull() ?: return@forEach
                upsertBookByFingerprint(
                    dao = dao,
                    hash = hash,
                    uriString = child.uri.toString(),
                    displayPath = name,
                    fileName = name,
                    format = format,
                    sizeBytes = size
                )
                onIndexed()
            }
        }
    }

    private suspend fun upsertBookByFingerprint(
        dao: LibraryDao,
        hash: String,
        uriString: String,
        displayPath: String,
        fileName: String,
        format: BookFormat,
        sizeBytes: Long
    ) {
        val existing = dao.getBookByHash(hash)
        if (existing == null) {
            dao.insertBook(
                BookEntity(
                    contentHash = hash,
                    uriString = uriString,
                    displayPath = displayPath,
                    title = fileName.substringBeforeLast('.'),
                    formatName = format.name,
                    fileSizeBytes = sizeBytes
                )
            )
        } else {
            // File was either moved/renamed OR a duplicate copy exists elsewhere
            val duplicates = existing.duplicatePaths
                .split("|")
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (existing.displayPath != displayPath) {
                duplicates.add(existing.displayPath)
            }
            dao.updateBook(
                existing.copy(
                    uriString = uriString,
                    displayPath = displayPath,
                    duplicatePaths = duplicates.joinToString("|")
                )
            )
        }
    }
}
