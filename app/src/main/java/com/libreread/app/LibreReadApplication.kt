package com.libreread.app

import android.app.Application
import com.libreread.app.data.LibreReadDatabase
import com.libreread.app.data.ReaderPreferences
import com.libreread.app.tts.TtsController

class LibreReadApplication : Application() {
    val database: LibreReadDatabase by lazy { LibreReadDatabase.getInstance(this) }
    val preferences: ReaderPreferences by lazy { ReaderPreferences(this) }

    override fun onCreate() {
        super.onCreate()
        TtsController.init(this)
    }
}
