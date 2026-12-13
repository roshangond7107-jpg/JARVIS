package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.util.Locale

/**
 * Explicit, user-started microphone foreground service. Android's speech provider
 * performs recognition; this service does not save or upload raw audio.
 */
class BackgroundVoiceService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var paused = false
    private var language = "AUTO"
    private var usingOnDeviceRecognizer = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVoiceService()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                pauseRecognition()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                language = intent.getStringExtra(EXTRA_LANGUAGE) ?: language
                if (active) { paused = false; beginRecognition() }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                language = intent.getStringExtra(EXTRA_LANGUAGE) ?: "AUTO"
                paused = false
                if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                    publishState(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                createNotificationChannel()
                startForeground(NOTIFICATION_ID, buildNotification())
                active = true
                publishState(true)
                beginRecognition()
            }
        }
        return START_NOT_STICKY
    }

    private fun beginRecognition() {
        if (!active || paused) return
        runCatching {
            // Reuse one recognizer instance across listening cycles. Recreating it after
            // every phrase can make some Android speech providers replay their startup chime.
            if (recognizer == null) {
                usingOnDeviceRecognizer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
                recognizer = if (usingOnDeviceRecognizer) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                } else {
                    SpeechRecognizer.createSpeechRecognizer(this)
                }.apply {
                    setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: android.os.Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit

                    override fun onResults(results: android.os.Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (phrase.isNotBlank() && active) {
                            pauseRecognition()
                            sendBroadcast(Intent(ACTION_PHRASE).setPackage(packageName)
                                .putExtra(EXTRA_PHRASE, phrase))
                        } else scheduleRestart(350)
                    }

                    override fun onPartialResults(partialResults: android.os.Bundle?) = Unit

                    override fun onError(error: Int) {
                        if (!active || paused) return
                        // If the on-device provider cannot handle this language, fall back
                        // once to Android's configured recognizer instead of looping forever.
                        if (usingOnDeviceRecognizer &&
                            (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                             error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                        ) {
                            runCatching { recognizer?.destroy() }
                            recognizer = null
                            usingOnDeviceRecognizer = false
                            scheduleRestart(250)
                        } else {
                            scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200 else 900)
                        }
                    }
                    })
                }
            }
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                when (language) {
                    "HINDI", "HINGLISH" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    "ENGLISH" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    else -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                }
            }
            recognizer?.startListening(request)
        }.onFailure {
            scheduleRestart(1500)
        }
    }

    private fun scheduleRestart(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        if (active && !paused) handler.postDelayed({ beginRecognition() }, delay)
    }

    private fun pauseRecognition() {
        paused = true
        handler.removeCallbacksAndMessages(null)
        // Cancel the current capture but keep the recognizer instance alive.
        // It is reused after JARVIS finishes speaking, reducing provider reinitialization.
        runCatching { recognizer?.cancel() }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, BackgroundVoiceService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 20, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this, 21, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS is listening")
            .setContentText("Microphone active · Tap Stop to turn it off")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Stop listening", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "JARVIS voice", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun publishState(isActive: Boolean) {
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra(EXTRA_ACTIVE, isActive))
    }

    private fun stopVoiceService() {
        active = false
        paused = true
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.stopListening() }
        recognizer?.destroy()
        recognizer = null
        usingOnDeviceRecognizer = false
        publishState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        usingOnDeviceRecognizer = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jarvis.assistant.voice.START"
        const val ACTION_STOP = "com.jarvis.assistant.voice.STOP"
        const val ACTION_PAUSE = "com.jarvis.assistant.voice.PAUSE"
        const val ACTION_RESUME = "com.jarvis.assistant.voice.RESUME"
        const val ACTION_PHRASE = "com.jarvis.assistant.voice.PHRASE"
        const val ACTION_STATE = "com.jarvis.assistant.voice.STATE"
        const val EXTRA_LANGUAGE = "language"
        const val EXTRA_PHRASE = "phrase"
        const val EXTRA_ACTIVE = "active"
        private const val CHANNEL_ID = "jarvis_background_voice"
        private const val NOTIFICATION_ID = 7401
    }
}
