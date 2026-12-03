package com.libreread.app.tts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.libreread.app.MainActivity

/**
 * Foreground Media Playback Service enabling 100% free, offline background TTS
 * playback even when the user locks their screen or switches to another app.
 */
class TtsPlaybackService : Service() {

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> TtsController.togglePlayPause()
            ACTION_PREV -> TtsController.previousSentence()
            ACTION_NEXT -> TtsController.nextSentence()
            ACTION_STOP -> {
                TtsController.stop()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline Read Aloud (TTS)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background Text-to-Speech controls"
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val state = TtsController.state.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun actionIntent(action: String, code: Int): PendingIntent =
            PendingIntent.getService(
                this,
                code,
                Intent(this, TtsPlaybackService::class.java).apply { this.action = action },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        val currentLine = state.sentences.getOrNull(state.currentSentenceIndex)
            ?: "Reading aloud offline..."

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(state.bookTitle.ifBlank { "LibreRead TTS" })
            .setContentText(currentLine)
            .setContentIntent(openAppIntent)
            .setOngoing(state.isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Prev", actionIntent(ACTION_PREV, 1))
            .addAction(
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isPlaying) "Pause" else "Play",
                actionIntent(ACTION_TOGGLE, 2)
            )
            .addAction(android.R.drawable.ic_media_next, "Next", actionIntent(ACTION_NEXT, 3))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", actionIntent(ACTION_STOP, 4))
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "libreread_tts_channel"
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_TOGGLE = "com.libreread.tts.TOGGLE"
        private const val ACTION_PREV = "com.libreread.tts.PREV"
        private const val ACTION_NEXT = "com.libreread.tts.NEXT"
        private const val ACTION_STOP = "com.libreread.tts.STOP"

        @Volatile
        private var isRunning: Boolean = false

        fun updateNotificationIfRunning(context: Context?) {
            if (!isRunning || context == null) return
            val intent = Intent(context, TtsPlaybackService::class.java)
            runCatching { context.startService(intent) }
        }
    }
}
