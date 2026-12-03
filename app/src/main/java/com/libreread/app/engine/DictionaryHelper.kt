package com.libreread.app.engine

import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Integrates with any offline dictionary or translation app installed on the device
 * (GoldenDict, ColorDict, Livio Offline Dictionaries, Google Translate offline packs, etc.).
 */
object DictionaryHelper {
    fun lookupOrTranslate(context: Context, selectedText: String) {
        val clean = selectedText.trim()
        if (clean.isEmpty()) return

        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, clean)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val pm = context.packageManager
        val canHandleProcessText = processTextIntent.resolveActivity(pm) != null
        val chooser = if (canHandleProcessText) {
            Intent.createChooser(processTextIntent, "Look up or Translate: $clean")
        } else {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, clean)
            }
            Intent.createChooser(sendIntent, "Look up or Translate: $clean")
        }
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }.onFailure {
            Toast.makeText(context, "No offline dictionary or translator app found.", Toast.LENGTH_SHORT).show()
        }
    }
}
