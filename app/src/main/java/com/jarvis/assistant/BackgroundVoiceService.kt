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
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import java.util.Locale

/**
 * Explicit, user-started microphone foreground service.
 *
 * Voice commands are handled here rather than being delegated to MainActivity, so
 * basic offline commands, short conversational replies, encrypted history and TTS
 * continue when the activity is not visible. Android controls speech-provider audio
 * cues and may still play a cue when a new recognition session starts.
 */
class BackgroundVoiceService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var paused = false
    private var processing = false
    private var language = "AUTO"
    private var usingOnDeviceRecognizer = false
    private var restartAttempts = 0
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingReply: String? = null
    private var activeStudyCard: OfflineKnowledgeStore.StoredCard? = null
    private var activeStudySubject: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Restore the user's selected language if Android recreates this service.
        language = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getString("language_mode_v1", "AUTO") ?: "AUTO"
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { handler.post { publishSpeaking(true) } }
                    override fun onDone(utteranceId: String?) { handler.post { finishReplyAndResume() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { handler.post { finishReplyAndResume() } }
                })
                pendingReply?.let { pendingReply = null; speakReply(it) }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            val wasEnabled = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean(BACKGROUND_ACTIVE_KEY, false)
            if (wasEnabled && SpeechRecognizer.isRecognitionAvailable(this)) {
                createNotificationChannel()
                startForeground(NOTIFICATION_ID, buildNotification())
                active = true
                paused = false
                publishState(true)
                beginRecognition()
            } else {
                publishState(false)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        when (intent?.action) {
            ACTION_QUERY_STATUS -> {
                publishState(active)
                if (!active) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_STOP -> {
                stopVoiceService()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> pauseRecognition()
            ACTION_INTERRUPT -> interruptSpeechAndResume()
            ACTION_RESUME -> {
                language = intent.getStringExtra(EXTRA_LANGUAGE) ?: language
                if (active) { paused = false; processing = false; beginRecognition() }
            }
            ACTION_START -> {
                language = intent.getStringExtra(EXTRA_LANGUAGE) ?: language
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
        // A user-started foreground session may be recreated by Android after process
        // pressure. Microphone restart is still subject to Android's current restrictions.
        return if (active) START_STICKY else START_NOT_STICKY
    }

    private fun beginRecognition() {
        if (!active || paused || processing) return
        runCatching {
            if (recognizer == null) {
                usingOnDeviceRecognizer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
                recognizer = if (usingOnDeviceRecognizer) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                } else SpeechRecognizer.createSpeechRecognizer(this)
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: android.os.Bundle?) { restartAttempts = 0 }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
                    override fun onPartialResults(partialResults: android.os.Bundle?) = Unit

                    override fun onResults(results: android.os.Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (phrase.isNotBlank() && active) handleRecognizedPhrase(phrase)
                        else scheduleRestart(350)
                    }

                    override fun onError(error: Int) {
                        if (!active || paused) return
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
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag())
            }
            recognizer?.startListening(request)
        }.onFailure { scheduleRestart(1500) }
    }

    private fun handleRecognizedPhrase(phrase: String) {
        processing = true
        paused = true
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
        val clean = phrase.trim().take(8_000)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val commandText = clean.let {
            if (it.startsWith("jarvis", ignoreCase = true)) it.drop("jarvis".length)
            else it
        }.trim().trimStart(',', ':')
        val spoken = commandText.lowercase(Locale.ROOT)
        val recent = runCatching { LocalConversationStore.load(this) }.getOrDefault(emptyList())
        val quickNotes = runCatching { LocalConversationStore.loadQuickNotes(this).toMutableList() }
            .getOrDefault(mutableListOf())

        val reply = when {
            spoken in setOf("help", "commands", "what can you do", "show commands", "कमांड बताओ", "तुम क्या कर सकते हो") ->
                "JARVIS commands: calculate or say square, cube, square root, power, percentage, average, prime, factorial, GCD, LCM, or convert units. Say quiz me, quiz me on Biology, show answer, got it, or review again for offline flashcards. Remembered cards return on a longer schedule; cards marked review again return soon. You can also say battery status, time, date, save a note followed by your note, show notes, delete note followed by its number, repeat last answer, what did I say, switch to Hindi, English or Hinglish, or stop listening. More offline commands are available in the app's Tools."
            spoken in setOf("battery", "battery level", "check battery", "what is my battery", "battery status", "बैटरी कितनी है", "बैटरी बताओ") -> {
                val manager = getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager
                val level = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                if (level in 0..100) "Battery level is $level percent." else "I couldn't read the battery level."
            }
            spoken in setOf("repeat", "repeat that", "say that again", "last answer", "repeat last answer", "फिर से बोलो") ->
                recent.lastOrNull { !it.fromUser }?.text ?: "I don't have an earlier reply to repeat."
            spoken in setOf("what did i say", "my last message", "repeat my last message", "मैंने क्या कहा", "मेरा पिछला मैसेज") ->
                recent.lastOrNull { it.fromUser }?.text ?: "I don't have an earlier message from you."
            spoken in setOf("who are you", "your name", "introduce yourself", "तुम कौन हो", "तुम्हारा नाम क्या है") ->
                "I'm JARVIS, your on-device assistant. I can handle offline commands, quick notes and basic conversation while background voice is enabled."
            spoken in setOf("stop listening", "turn off listening", "सुनना बंद करो") -> {
                val response = "Background listening stopped."
                saveTurn(clean, response, recent)
                broadcastReply(clean, response)
                stopVoiceService()
                return
            }
            spoken in setOf("stop speaking", "stop talking", "चुप हो जाओ", "बोलना बंद करो") -> {
                textToSpeech?.stop()
                "Okay. Voice output stopped."
            }
            spoken in setOf("switch to hindi", "hindi mode", "हिंदी में बोलो", "हिंदी में बात करो") -> {
                language = "HINDI"; prefs.edit().putString("language_mode_v1", language).apply()
                "हिंदी मोड चालू है।"
            }
            spoken in setOf("switch to english", "english mode", "speak english") -> {
                language = "ENGLISH"; prefs.edit().putString("language_mode_v1", language).apply()
                "English mode is on."
            }
            spoken in setOf("switch to hinglish", "hinglish mode") -> {
                language = "HINGLISH"; prefs.edit().putString("language_mode_v1", language).apply()
                "Hinglish mode is on."
            }
            spoken.startsWith("take a note ") || spoken.startsWith("note ") ||
                spoken.startsWith("याद रखना ") || spoken.startsWith("नोट ") -> {
                // Keep the user's original capitalization in saved notes.
                val note = when {
                    commandText.startsWith("take a note ", ignoreCase = true) -> commandText.drop("take a note ".length)
                    commandText.startsWith("note ", ignoreCase = true) -> commandText.drop("note ".length)
                    commandText.startsWith("याद रखना ") -> commandText.removePrefix("याद रखना ")
                    else -> commandText.removePrefix("नोट ")
                }.trim()
                if (note.isNotBlank() && note.length <= 500 && quickNotes.size < 50) {
                    quickNotes.add(0, note)
                    runCatching { LocalConversationStore.saveQuickNotes(this, quickNotes) }
                        .fold({ "Saved locally in Quick Notes." }, { "I couldn't securely save that note." })
                } else "I couldn't save that note. Keep it under 500 characters."
            }
            spoken in setOf("show notes", "list notes", "my notes", "मेरे नोट्स दिखाओ", "नोट्स दिखाओ") ->
                if (quickNotes.isEmpty()) "You don't have any saved quick notes yet."
                else "Your saved notes: " + quickNotes.take(10).mapIndexed { index, note -> "${index + 1}. $note" }.joinToString(". ")
            spoken.startsWith("delete note ") -> {
                val index = spoken.substringAfter("delete note ").trim().toIntOrNull()
                if (index == null || index !in 1..quickNotes.size) "Choose a valid note number."
                else {
                    quickNotes.removeAt(index - 1)
                    runCatching { LocalConversationStore.saveQuickNotes(this, quickNotes) }
                        .fold({ "Deleted note $index." }, { "I couldn't update saved notes securely." })
                }
            }
            spoken in setOf("quiz me", "start quiz", "flashcard", "start flashcards") ->
                nextStudyCard()
            spoken.startsWith("quiz me ") || spoken.startsWith("start quiz on ") ->
                nextStudyCard(spoken.removePrefix("quiz me ").removePrefix("start quiz on ").trim().removePrefix("on "))
            spoken in setOf("next question", "next flashcard", "next card") ->
                nextStudyCard(activeStudySubject)
            spoken in setOf("show answer", "reveal answer", "answer") -> {
                val card = activeStudyCard
                if (card == null) "There is no active quiz card. Say: quiz me."
                else "Answer. ${card.subject}. ${card.answer}. Say got it if you remembered, or review again if you need practice."
            }
            spoken in setOf("got it", "i knew it", "remembered", "easy", "मुझे आता था", "याद था") ->
                recordActiveStudyReview(true)
            spoken in setOf("review again", "didn't know", "did not know", "forgot", "need practice", "फिर से पढ़ना है") ->
                recordActiveStudyReview(false)
            spoken in setOf("end quiz", "stop quiz", "finish quiz") -> {
                activeStudyCard = null
                activeStudySubject = null
                "Quiz ended. Your study material remains saved offline."
            }
            else -> OfflineAssistant.handle(commandText)
                ?: OfflineConversationEngine.respond(commandText, language, recent)
                ?: VoiceReplyPolicy.notUnderstood(language)
        }
        saveTurn(clean, reply, recent)
        broadcastReply(clean, reply)
        speakReply(reply)
    }

    private fun nextStudyCard(subjectQuery: String? = null): String {
        val coordinator = OfflineLearningCoordinator(this)
        return try {
            val card = coordinator.randomReviewCard(subjectQuery)
            if (card == null) {
                activeStudyCard = null
                activeStudySubject = null
                val subjectLabel = subjectQuery?.takeIf { it.isNotBlank() }?.let { " for $it" }.orEmpty()
                "No saved review cards$subjectLabel yet. Learn or import study material first."
            } else {
                activeStudyCard = card
                activeStudySubject = card.subject
                "Offline quick quiz. ${card.subject}. Question: ${card.prompt}. Say show answer when ready, then say got it or review again."
            }
        } catch (_: Exception) {
            "I couldn't open the offline study cards right now."
        } finally {
            coordinator.close()
        }
    }

    private fun recordActiveStudyReview(recalled: Boolean): String {
        val card = activeStudyCard ?: return "No active flashcard to review. Say quiz me first."
        val coordinator = OfflineLearningCoordinator(this)
        return try {
            coordinator.recordReview(card, recalled)
            activeStudyCard = null
            if (recalled) "Marked as remembered. I'll bring it back later for revision. Say next question to continue."
            else "Added to your short-term review queue. You'll see it again soon. Say next question to continue."
        } catch (_: Exception) {
            "I couldn't save the review result. The card is still available."
        } finally {
            coordinator.close()
        }
    }

    private fun saveTurn(input: String, reply: String, recent: List<ChatMessage>) {
        runCatching {
            LocalConversationStore.save(this, (recent + listOf(
                ChatMessage(fromUser = true, text = input),
                ChatMessage(fromUser = false, text = reply)
            )).takeLast(100))
        }
    }

    private fun broadcastReply(input: String, reply: String) {
        sendBroadcast(Intent(ACTION_RESPONSE).setPackage(packageName)
            .putExtra(EXTRA_PHRASE, input).putExtra(EXTRA_REPLY, reply))
    }

    private fun speakReply(reply: String) {
        if (!ttsReady || textToSpeech == null) {
            pendingReply = reply
            // Do not stall recognition indefinitely if the TTS engine is unavailable.
            handler.postDelayed({ if (pendingReply == reply) finishReplyAndResume() }, 2500)
            return
        }
        val locale = when (language) {
            "HINDI" -> Locale.forLanguageTag("hi-IN")
            "ENGLISH" -> Locale.forLanguageTag("en-IN")
            "HINGLISH" -> if (reply.any { it.code in 0x0900..0x097F }) Locale.forLanguageTag("hi-IN") else Locale.forLanguageTag("en-IN")
            else -> if (reply.any { it.code in 0x0900..0x097F }) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
        }
        val availability = textToSpeech?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        if (availability < TextToSpeech.LANG_AVAILABLE) textToSpeech?.setLanguage(Locale.getDefault())
        val spokenText = VoiceReplyPolicy.conciseForSpeech(reply)
        publishSpeaking(true)
        val speakResult = textToSpeech?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
            ?: TextToSpeech.ERROR
        if (speakResult != TextToSpeech.SUCCESS) {
            finishReplyAndResume()
            return
        }
        // A long saved-note reply can exceed 20 seconds. Keep a generous bounded
        // watchdog in case a TTS engine fails to deliver its completion callback.
        val watchdogMs = (10_000L + reply.length * 180L).coerceAtMost(90_000L)
        handler.postDelayed({ if (processing) finishReplyAndResume() }, watchdogMs)
    }

    private fun finishReplyAndResume() {
        if (!active || !processing) return
        handler.removeCallbacksAndMessages(null)
        pendingReply = null
        processing = false
        paused = false
        publishSpeaking(false)
        beginRecognition()
    }

    private fun interruptSpeechAndResume() {
        if (!active) return
        handler.removeCallbacksAndMessages(null)
        pendingReply = null
        runCatching { textToSpeech?.stop() }
        runCatching { recognizer?.cancel() }
        processing = false
        paused = false
        publishSpeaking(false)
        beginRecognition()
    }

    private fun publishSpeaking(isSpeaking: Boolean) {
        sendBroadcast(Intent(ACTION_SPEECH_STATE).setPackage(packageName)
            .putExtra(EXTRA_SPEAKING, isSpeaking))
    }

    private fun languageTag(): String = when (language) {
        "HINDI", "HINGLISH" -> "hi-IN"
        "ENGLISH" -> "en-IN"
        else -> Locale.getDefault().toLanguageTag()
    }

    private fun scheduleRestart(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        if (active && !paused && !processing) {
            val backoff = (delay * (1L shl restartAttempts.coerceAtMost(3))).coerceAtMost(8_000L)
            restartAttempts = (restartAttempts + 1).coerceAtMost(4)
            handler.postDelayed({ beginRecognition() }, backoff)
        }
    }

    private fun pauseRecognition() {
        paused = true
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, BackgroundVoiceService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(this, 20, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openPending = PendingIntent.getActivity(this, 21, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS background voice is on")
            .setContentText("Microphone active · Offline commands and replies · Tap Stop to turn it off")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop listening", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "JARVIS voice", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun publishState(isActive: Boolean) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(BACKGROUND_ACTIVE_KEY, isActive).apply()
        sendBroadcast(Intent(ACTION_STATE).setPackage(packageName).putExtra(EXTRA_ACTIVE, isActive))
    }

    private fun stopVoiceService() {
        active = false
        paused = true
        processing = false
        handler.removeCallbacksAndMessages(null)
        runCatching { textToSpeech?.stop() }
        publishSpeaking(false)
        runCatching { recognizer?.stopListening() }
        recognizer?.destroy()
        recognizer = null
        usingOnDeviceRecognizer = false
        restartAttempts = 0
        publishState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep the explicitly enabled foreground session alive when the app is swiped
        // from Recents. Android/OEM battery policy can still terminate foreground work.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (active) publishState(false)
        active = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ttsReady = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jarvis.assistant.voice.START"
        const val ACTION_STOP = "com.jarvis.assistant.voice.STOP"
        const val ACTION_PAUSE = "com.jarvis.assistant.voice.PAUSE"
        const val ACTION_INTERRUPT = "com.jarvis.assistant.voice.INTERRUPT"
        const val ACTION_RESUME = "com.jarvis.assistant.voice.RESUME"
        const val ACTION_PHRASE = "com.jarvis.assistant.voice.PHRASE"
        const val ACTION_RESPONSE = "com.jarvis.assistant.voice.RESPONSE"
        const val ACTION_STATE = "com.jarvis.assistant.voice.STATE"
        const val ACTION_SPEECH_STATE = "com.jarvis.assistant.voice.SPEECH_STATE"
        const val ACTION_QUERY_STATUS = "com.jarvis.assistant.voice.QUERY_STATUS"
        const val EXTRA_LANGUAGE = "language"
        const val EXTRA_PHRASE = "phrase"
        const val EXTRA_REPLY = "reply"
        const val EXTRA_ACTIVE = "active"
        const val EXTRA_SPEAKING = "speaking"
        private const val PREFS = "jarvis_local"
        private const val BACKGROUND_ACTIVE_KEY = "background_voice_active_v1"
        private const val CHANNEL_ID = "jarvis_background_voice"
        private const val NOTIFICATION_ID = 7401
        private const val UTTERANCE_ID = "jarvis-background-reply"
    }
}
