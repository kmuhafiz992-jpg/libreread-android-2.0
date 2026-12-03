package com.libreread.app.tts

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsUiState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val bookTitle: String = "",
    val sentences: List<String> = emptyList(),
    val currentSentenceIndex: Int = 0,
    val speechRate: Float = 1.0f,
    val selectedVoiceName: String = "Default",
    val availableOfflineVoices: List<String> = emptyList()
)

/**
 * Offline Text-to-Speech controller using Android's built-in TTS engine.
 * - Highlights the currently spoken sentence
 * - Triggers auto page/chapter advance when a chapter ends
 * - Runs through TtsPlaybackService so background playback (screen locked / other apps)
 *   is completely free and offline.
 */
object TtsController {
    private var tts: TextToSpeech? = null
    private var appContext: Context? = null
    private var onChapterFinishedCallback: (() -> Unit)? = null

    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    fun init(context: Context) {
        if (tts != null) return
        appContext = context.applicationContext
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                engine.language = Locale.getDefault()
                val offlineVoices = runCatching {
                    engine.voices
                        ?.filter { !it.isNetworkConnectionRequired }
                        ?.map { it.name }
                        ?.sorted()
                        ?: emptyList()
                }.getOrDefault(emptyList())

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        val current = _state.value
                        if (!current.isPlaying) return
                        val nextIdx = current.currentSentenceIndex + 1
                        if (nextIdx < current.sentences.size) {
                            _state.value = current.copy(currentSentenceIndex = nextIdx)
                            speakCurrentSentence()
                        } else {
                            onChapterFinishedCallback?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        pause()
                    }
                })
                _state.value = _state.value.copy(
                    isReady = true,
                    availableOfflineVoices = offlineVoices
                )
            }
        }
    }

    fun startReading(
        bookTitle: String,
        chapterText: String,
        startSentenceIndex: Int = 0,
        speechRate: Float = _state.value.speechRate,
        onChapterFinished: () -> Unit
    ) {
        onChapterFinishedCallback = onChapterFinished
        val sentences = splitIntoSentences(chapterText)
        if (sentences.isEmpty()) return
        val safeIdx = startSentenceIndex.coerceIn(0, sentences.lastIndex)
        _state.value = _state.value.copy(
            isPlaying = true,
            bookTitle = bookTitle,
            sentences = sentences,
            currentSentenceIndex = safeIdx,
            speechRate = speechRate
        )
        tts?.setSpeechRate(speechRate)
        startBackgroundService()
        speakCurrentSentence()
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.isPlaying) {
            pause()
        } else if (current.sentences.isNotEmpty()) {
            _state.value = current.copy(isPlaying = true)
            startBackgroundService()
            speakCurrentSentence()
        }
    }

    fun pause() {
        tts?.stop()
        _state.value = _state.value.copy(isPlaying = false)
        TtsPlaybackService.updateNotificationIfRunning(appContext)
    }

    fun stop() {
        tts?.stop()
        _state.value = _state.value.copy(isPlaying = false, currentSentenceIndex = 0)
        appContext?.stopService(Intent(appContext, TtsPlaybackService::class.java))
    }

    fun nextSentence() {
        val current = _state.value
        if (current.sentences.isEmpty()) return
        val next = (current.currentSentenceIndex + 1).coerceAtMost(current.sentences.lastIndex)
        _state.value = current.copy(currentSentenceIndex = next)
        if (current.isPlaying) speakCurrentSentence()
    }

    fun previousSentence() {
        val current = _state.value
        if (current.sentences.isEmpty()) return
        val prev = (current.currentSentenceIndex - 1).coerceAtLeast(0)
        _state.value = current.copy(currentSentenceIndex = prev)
        if (current.isPlaying) speakCurrentSentence()
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 2.5f)
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
        if (_state.value.isPlaying) speakCurrentSentence()
    }

    fun selectVoice(voiceName: String) {
        val engine = tts ?: return
        val match: Voice? = runCatching {
            engine.voices?.firstOrNull { it.name == voiceName }
        }.getOrNull()
        if (match != null) {
            engine.voice = match
            _state.value = _state.value.copy(selectedVoiceName = voiceName)
            if (_state.value.isPlaying) speakCurrentSentence()
        }
    }

    private fun speakCurrentSentence() {
        val current = _state.value
        val sentence = current.sentences.getOrNull(current.currentSentenceIndex) ?: return
        tts?.speak(
            sentence,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "utt_${current.currentSentenceIndex}"
        )
        TtsPlaybackService.updateNotificationIfRunning(appContext)
    }

    private fun startBackgroundService() {
        val ctx = appContext ?: return
        val intent = Intent(ctx, TtsPlaybackService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
    }

    fun splitIntoSentences(text: String): List<String> =
        text.split(Regex("""(?<=[.!?।؟])\s+|\n+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
