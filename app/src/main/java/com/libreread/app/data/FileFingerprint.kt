package com.libreread.app.data

import android.content.ContentResolver
import android.net.Uri
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * Generates a deterministic SHA-256 content fingerprint for any book/document.
 * Because reading state, bookmarks, highlights, and notes are keyed by contentHash
 * instead of file path, they persist automatically if the user moves, renames, or
 * deletes and re-downloads the file later — and duplicate files are detected automatically.
 */
object FileFingerprint {
    private const val SAMPLE_BYTES = 64 * 1024 // 64 KB head/mid/tail chunks

    fun computeForFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val length = file.length()
        digest.update(length.toString().toByteArray())
        RandomAccessFile(file, "r").use { raf ->
            if (length <= SAMPLE_BYTES * 3L) {
                val buffer = ByteArray(8192)
                var read = raf.read(buffer)
                while (read > 0) {
                    digest.update(buffer, 0, read)
                    read = raf.read(buffer)
                }
            } else {
                val chunk = ByteArray(SAMPLE_BYTES)
                // Head
                raf.seek(0)
                digest.update(chunk, 0, raf.read(chunk).coerceAtLeast(0))
                // Middle
                raf.seek(length / 2)
                digest.update(chunk, 0, raf.read(chunk).coerceAtLeast(0))
                // Tail
                raf.seek((length - SAMPLE_BYTES).coerceAtLeast(0))
                digest.update(chunk, 0, raf.read(chunk).coerceAtLeast(0))
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeForUri(contentResolver: ContentResolver, uri: Uri, fileSizeHint: Long = -1L): String {
        val digest = MessageDigest.getInstance("SHA-256")
        if (fileSizeHint >= 0) {
            digest.update(fileSizeHint.toString().toByteArray())
        }
        contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(8192)
            var totalRead = 0L
            val maxBytes = 256 * 1024L
            var read = stream.read(buffer)
            while (read > 0 && totalRead < maxBytes) {
                digest.update(buffer, 0, read)
                totalRead += read
                read = stream.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
