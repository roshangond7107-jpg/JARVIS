package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.JarvisHome
import java.util.Locale

data class ChatMessage(val fromUser: Boolean, val text: String, val sources: List<ChatSource> = emptyList())

class MainActivity : ComponentActivity() {
    private lateinit var offlineLearningCoordinator: OfflineLearningCoordinator
    private val offlineLearningReady = mutableStateOf(false)
    private val conversation = mutableStateListOf<ChatMessage>()
    private val savedSessions = mutableStateListOf<LocalConversationStore.SavedSession>()
    private var activeSessionId = "default"
    private val personalMemories = mutableStateListOf<LocalConversationStore.SavedMemory>()
    private val quickNotes = mutableStateListOf<String>()
    private val transcript = mutableStateOf("")
    private val assistantReply = mutableStateOf("Ready when you are.")
    private val brainStatus = mutableStateOf("NOT CONNECTED")
    private val listening = mutableStateOf(false)
    private val backgroundListening = mutableStateOf(false)
    private var pendingBackgroundStart = false
    private var voiceReceiverRegistered = false
    private val voiceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BackgroundVoiceService.ACTION_RESPONSE -> {
                    val phrase = intent.getStringExtra(BackgroundVoiceService.EXTRA_PHRASE).orEmpty()
                    val reply = intent.getStringExtra(BackgroundVoiceService.EXTRA_REPLY).orEmpty()
                    if (phrase.isNotBlank() && reply.isNotBlank()) {
                        if (conversation.lastOrNull()?.let { it.fromUser && it.text == phrase } != true) {
                            conversation.add(ChatMessage(fromUser = true, text = phrase))
                        }
                        conversation.add(ChatMessage(fromUser = false, text = reply))
                        while (conversation.size > 100) conversation.removeAt(0)
                        transcript.value = phrase
                        assistantReply.value = reply
                        brainStatus.value = "BACKGROUND · OFFLINE"
                        persistConversation()
                    }
                }
                BackgroundVoiceService.ACTION_STATE -> {
                    val active = intent.getBooleanExtra(BackgroundVoiceService.EXTRA_ACTIVE, false)
                    backgroundListening.value = active; listening.value = active
                    if (!active) voiceConversationActive.value = false
                }
                BackgroundVoiceService.ACTION_SPEECH_STATE -> {
                    speaking.value = intent.getBooleanExtra(BackgroundVoiceService.EXTRA_SPEAKING, false)
                }
            }
        }
    }
    private val sending = mutableStateOf(false)
    private val speaking = mutableStateOf(false)
    private val voiceConversationActive = mutableStateOf(false)
    private val webSearchEnabled = mutableStateOf(false)
    private val autoSpeakEnabled = mutableStateOf(false)
    private val classicJarvisVoice = mutableStateOf(true)
    private val keepScreenAwake = mutableStateOf(false)
    private val reducedMotion = mutableStateOf(false)
    private val intelligenceNotificationsEnabled = mutableStateOf(true)
    private val languageMode = mutableStateOf("AUTO")
    private val conversationMode = mutableStateOf("NORMAL")
    private val backendUrl = mutableStateOf("")
    private val backendToken = mutableStateOf("")
    private val backendTestStatus = mutableStateOf("")
    private val backendTesting = mutableStateOf(false)
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var activeStudyCard: OfflineKnowledgeStore.StoredCard? = null
    private var activeStudySubject: String? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                if (pendingBackgroundStart) { pendingBackgroundStart = false; requestBackgroundNotificationPermission() }
                else launchSpeechRecognition()
            } else {
                pendingBackgroundStart = false; assistantReply.value = "Microphone permission is needed for voice input."
            }
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { startBackgroundVoiceService() }

    private val intelligenceNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
                .putBoolean("intelligence_notification_permission_asked", true).apply()
            if (granted && intelligenceNotificationsEnabled.value) {
                JarvisNotificationScheduler.schedule(this)
            } else if (!granted) {
                intelligenceNotificationsEnabled.value = false
                getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
                    .putBoolean("intelligence_notifications_enabled_v1", false).apply()
                assistantReply.value = "Daily briefings remain off until notification permission is allowed."
            }
        }

    private val studyArchiveLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                assistantReply.value = "Importing NCERT PDFs locally. Keep JARVIS open until the import finishes."
                Thread {
                    val result = runCatching {
                        LocalStudyArchiveImporter.importZip(this, uri, offlineLearningCoordinator)
                    }
                    runOnUiThread {
                        result.onSuccess { report ->
                            offlineLearningReady.value = true
                            brainStatus.value = "NCERT LIBRARY · LOCAL"
                            assistantReply.value = buildString {
                                append("NCERT import complete. ")
                                append("${report.importedDocuments} PDFs learned, ")
                                append("${report.storedChunks} searchable sections and ")
                                append("${report.generatedCards} revision cards created.")
                                if (report.skippedEntries > 0) append(" ${report.skippedEntries} non-chapter files skipped.")
                                if (report.errors.isNotEmpty()) append(" Some files need attention: ${report.errors.joinToString("; ").take(500)}")
                            }
                        }.onFailure { error ->
                            assistantReply.value = "NCERT import failed: ${error.message ?: "the archive could not be read"}"
                        }
                    }
                }.start()
            }
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            listening.value = false
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                transcript.value = spoken
                sendMessage(spoken)
            } else {
                assistantReply.value = "I didn't catch that. You can try again."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        offlineLearningCoordinator = OfflineLearningCoordinator(this)
        NcertSyncScheduler.schedule(this)
        Thread {
            runCatching { OfflineNeetKnowledgeBootstrap.seed(this, offlineLearningCoordinator) }
                .onSuccess { runOnUiThread { offlineLearningReady.value = true } }
                .onFailure { runOnUiThread { assistantReply.value = "Offline NEET library could not be prepared: ${it.message ?: "storage error"}" } }
            runCatching {
                NcertAutoSync.syncAllNcert(this, offlineLearningCoordinator) { status ->
                    runOnUiThread {
                        brainStatus.value = status
                        if (status.startsWith("NCERT VERIFIED")) {
                            offlineLearningReady.value = true
                            assistantReply.value = status
                        }
                    }
                }
            }.onFailure {
                runOnUiThread { brainStatus.value = "NCERT SYNC · RETRY LATER" }
            }
        }.start()
        loadConversationSessions()
        runCatching { LocalConversationStore.loadMemories(this) }
            .onSuccess { personalMemories.addAll(it) }
            .onFailure { assistantReply.value = "Personal memory couldn't be unlocked; stored data was preserved." }
        val voiceFilter = IntentFilter().apply {
            addAction(BackgroundVoiceService.ACTION_RESPONSE)
            addAction(BackgroundVoiceService.ACTION_STATE)
            addAction(BackgroundVoiceService.ACTION_SPEECH_STATE)
        }
        ContextCompat.registerReceiver(this, voiceReceiver, voiceFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        voiceReceiverRegistered = true
        runCatching { LocalConversationStore.loadQuickNotes(this) }
            .onSuccess { quickNotes.addAll(it) }
            .onFailure { assistantReply.value = "Quick Notes couldn't be opened securely. Stored data has been preserved." }
        val localPrefs = getSharedPreferences("jarvis_local", MODE_PRIVATE)
        backendUrl.value = localPrefs.getString("backend_url_v1", BuildConfig.JARVIS_API_BASE_URL).orEmpty()
        runCatching { LocalConversationStore.loadClientToken(this) }
            .onSuccess { backendToken.value = it.orEmpty() }
            .onFailure { assistantReply.value = "Saved backend credentials couldn't be opened securely." }
        backgroundListening.value = localPrefs.getBoolean("background_voice_active_v1", false)
        voiceConversationActive.value = backgroundListening.value
        listening.value = backgroundListening.value
        autoSpeakEnabled.value = localPrefs.getBoolean("auto_speak_v1", false)
        classicJarvisVoice.value = localPrefs.getBoolean("classic_jarvis_voice_v1", true)
        keepScreenAwake.value = localPrefs.getBoolean("keep_screen_awake_v1", false)
        reducedMotion.value = localPrefs.getBoolean("reduced_motion_v1", false)
        intelligenceNotificationsEnabled.value = localPrefs.getBoolean("intelligence_notifications_enabled_v1", true)
        windowFlagForKeepScreenAwake(keepScreenAwake.value)
        webSearchEnabled.value = localPrefs.getBoolean("web_search_v1", false)
        languageMode.value = localPrefs.getString("language_mode_v1", "AUTO") ?: "AUTO"
        conversationMode.value = localPrefs.getString("conversation_mode_v1", "NORMAL") ?: "NORMAL"
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { runOnUiThread { speaking.value = true } }
                    override fun onDone(utteranceId: String?) { runOnUiThread { speaking.value = false; resumeVoiceConversationIfActive() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { runOnUiThread { speaking.value = false; resumeVoiceConversationIfActive() } }
                })
                textToSpeech?.language = Locale.getDefault()
                pendingSpeech?.let { queued ->
                    pendingSpeech = null
                    // The queued speech was explicitly requested or auto-enabled.
                    speakText(queued, concise = false)
                }
            }
        }
        setContent {
            JarvisHome(
                appVersion = BuildConfig.VERSION_NAME,
                onNeetKnowledgeClick = { sendMessage("NEET knowledge status") },
                onImportStudyArchiveClick = ::launchStudyArchiveImport,
                transcript = transcript.value,
                reply = assistantReply.value,
                brainStatus = brainStatus.value,
                listening = listening.value,
                backgroundListening = backgroundListening.value,
                onToggleBackgroundListening = ::toggleBackgroundListening,
                sending = sending.value,
                speaking = speaking.value,
                voiceConversationActive = voiceConversationActive.value,
                webSearchEnabled = webSearchEnabled.value,
                languageMode = languageMode.value,
                conversationMode = conversationMode.value,
                onLanguageModeChange = { selected ->
                    languageMode.value = selected
                    localPrefs.edit().putString("language_mode_v1", selected).apply()
                },
                onConversationModeChange = { selected ->
                    conversationMode.value = selected
                    localPrefs.edit().putString("conversation_mode_v1", selected).apply()
                },
                onToggleWebSearch = {
                    webSearchEnabled.value = !webSearchEnabled.value
                    getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
                        .putBoolean("web_search_v1", webSearchEnabled.value).apply()
                },
                autoSpeakEnabled = autoSpeakEnabled.value,
                classicJarvisVoice = classicJarvisVoice.value,
                onToggleClassicJarvisVoice = {
                    classicJarvisVoice.value = !classicJarvisVoice.value
                    localPrefs.edit().putBoolean("classic_jarvis_voice_v1", classicJarvisVoice.value).apply()
                },
                onToggleAutoSpeak = {
                    autoSpeakEnabled.value = !autoSpeakEnabled.value
                    if (!autoSpeakEnabled.value) pendingSpeech = null
                    localPrefs.edit().putBoolean("auto_speak_v1", autoSpeakEnabled.value).apply()
                },
                keepScreenAwake = keepScreenAwake.value,
                onToggleKeepScreenAwake = {
                    keepScreenAwake.value = !keepScreenAwake.value
                    localPrefs.edit().putBoolean("keep_screen_awake_v1", keepScreenAwake.value).apply()
                    windowFlagForKeepScreenAwake(keepScreenAwake.value)
                },
                reducedMotion = reducedMotion.value,
                onToggleReducedMotion = {
                    reducedMotion.value = !reducedMotion.value
                    localPrefs.edit().putBoolean("reduced_motion_v1", reducedMotion.value).apply()
                },
                intelligenceNotificationsEnabled = intelligenceNotificationsEnabled.value,
                onToggleIntelligenceNotifications = {
                    intelligenceNotificationsEnabled.value = !intelligenceNotificationsEnabled.value
                    localPrefs.edit().putBoolean("intelligence_notifications_enabled_v1", intelligenceNotificationsEnabled.value).apply()
                    if (intelligenceNotificationsEnabled.value) configureIntelligenceNotifications()
                    else JarvisNotificationScheduler.cancel(this)
                },
                messages = conversation,
                conversationSessions = savedSessions,
                activeConversationId = activeSessionId,
                onNewConversation = ::newConversation,
                onOpenConversation = ::openConversation,
                personalMemoryCount = personalMemories.size,
                onShowMemories = ::showPersonalMemories,
                notes = quickNotes,
                onAddNote = { note ->
                    val clean = note.trim()
                    if (clean.isNotEmpty() && clean.length <= 500 && quickNotes.size < 50) {
                        quickNotes.add(0, clean)
                        LocalConversationStore.saveQuickNotes(this, quickNotes)
                    }
                },
                onDeleteNote = { note ->
                    quickNotes.remove(note)
                    LocalConversationStore.saveQuickNotes(this, quickNotes)
                },
                onTextChanged = { transcript.value = it },
                onSend = ::sendMessage,
                onResearchClick = ::startResearch,
                onToggleVoiceConversation = ::toggleBackgroundListening,
                onSpeakClick = { if (speaking.value) stopSpeaking() else speakReply() },
                onClearHistory = ::clearConversation,
                onExportConversation = ::exportConversation,
                backendUrl = backendUrl.value,
                backendTokenConfigured = backendToken.value.isNotBlank(),
                backendTestStatus = backendTestStatus.value,
                backendTesting = backendTesting.value,
                onTestBackendConnection = { url, draftToken ->
                    val token = draftToken.ifBlank { backendToken.value }
                    backendTesting.value = true
                    backendTestStatus.value = "Checking secure connection…"
                    ChatApi.checkConnection(url, token) { result ->
                        runOnUiThread {
                            backendTesting.value = false
                            backendTestStatus.value = result.getOrElse { it.message ?: "Connection test failed." }
                        }
                    }
                },
                onSaveBackendConfig = { url, token ->
                    val saveResult = runCatching {
                        val normalizedUrl = ChatApi.validateBaseUrl(url)
                        if (token.isNotBlank()) LocalConversationStore.saveClientToken(this, token)
                        normalizedUrl
                    }
                    saveResult.onSuccess { normalizedUrl ->
                        backendUrl.value = normalizedUrl
                        if (token.isNotBlank()) backendToken.value = token
                        localPrefs.edit().putString("backend_url_v1", normalizedUrl).apply()
                        backendTestStatus.value = ""
                    }.onFailure {
                        assistantReply.value = "Backend settings were not saved: " + (it.message ?: "invalid configuration")
                    }
                },
                onClearBackendConfig = {
                    runCatching { LocalConversationStore.clearClientToken(this) }
                        .onSuccess {
                            backendToken.value = ""
                            backendUrl.value = ""
                            localPrefs.edit().remove("backend_url_v1").apply()
                        }
                        .onFailure { assistantReply.value = "Could not remove backend credentials securely." }
                }
            )
        }
        configureIntelligenceNotifications()
    }

    private fun windowFlagForKeepScreenAwake(enabled: Boolean) {
        if (enabled) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun configureIntelligenceNotifications() {
        if (!intelligenceNotificationsEnabled.value) {
            JarvisNotificationScheduler.cancel(this)
            return
        }
        if (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            JarvisNotificationScheduler.schedule(this)
            return
        }
        val prefs = getSharedPreferences("jarvis_local", MODE_PRIVATE)
        if (!prefs.getBoolean("intelligence_notification_permission_asked", false)) {
            intelligenceNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            intelligenceNotificationsEnabled.value = false
            prefs.edit().putBoolean("intelligence_notifications_enabled_v1", false).apply()
            assistantReply.value = "Allow JARVIS notifications in Android Settings, then turn Daily Briefings on."
        }
    }

    private fun exportConversation() {
        if (conversation.isEmpty()) {
            assistantReply.value = "There is no conversation to export yet."
            return
        }
        val exportedText = buildString {
            appendLine("J.A.R.V.I.S. — Conversation Export")
            appendLine()
            conversation.forEach { message ->
                appendLine(if (message.fromUser) "YOU" else "JARVIS")
                appendLine(message.text)
                if (message.sources.isNotEmpty()) {
                    message.sources.forEach { source ->
                        appendLine("Source: ${source.title} — ${source.url}")
                    }
                }
                appendLine()
            }
        }.take(200_000)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "JARVIS conversation")
            putExtra(Intent.EXTRA_TEXT, exportedText)
        }
        runCatching { startActivity(Intent.createChooser(shareIntent, "Export conversation")) }
            .onFailure { assistantReply.value = "Could not open the share sheet." }
    }

    private fun launchStudyArchiveImport() {
        studyArchiveLauncher.launch(arrayOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/octet-stream"
        ))
    }

    private fun sendMessage(message: String) {
        val cleanMessage = message.trim()
        if (cleanMessage.isEmpty()) {
            assistantReply.value = "Tell me what you need."
            return
        }
        if (sending.value) return
        if (cleanMessage.length > 8_000) {
            assistantReply.value = "That message is too long. Please keep it under 8,000 characters."
            return
        }
        conversation.add(ChatMessage(fromUser = true, text = cleanMessage))
        if (conversation.size > 100) conversation.removeAt(0)
        transcript.value = ""
        persistConversation()
        val recentContext = conversation.dropLast(1).takeLast(20)

        // Device-only memory and chat controls run before backend/network access.
        val spokenCommand = cleanMessage.lowercase(Locale.ROOT).removePrefix("jarvis").trim().trimStart(',', ':')
        when {
            spokenCommand.startsWith("remember that ") || spokenCommand.startsWith("remember ") ||
                spokenCommand.startsWith("याद रखना ") || spokenCommand.startsWith("मेरे बारे में याद रखना ") -> {
                val memory = when {
                    spokenCommand.startsWith("remember that ") -> cleanMessage.substringAfter("remember that ")
                    spokenCommand.startsWith("remember ") -> cleanMessage.substringAfter("remember ")
                    spokenCommand.startsWith("मेरे बारे में याद रखना ") -> cleanMessage.substringAfter("मेरे बारे में याद रखना ")
                    else -> cleanMessage.substringAfter("याद रखना ")
                }
                savePersonalMemory(memory); return
            }
            spokenCommand in setOf("what do you remember about me", "show my memories", "list memories", "मेरे बारे में क्या याद है") -> {
                showPersonalMemories(); return
            }
            spokenCommand.startsWith("forget memory ") || spokenCommand.startsWith("delete memory ") -> {
                val index = spokenCommand.substringAfter("memory ").trim().toIntOrNull()
                if (index == null || index !in 1..personalMemories.size) finishLocalCommand("Choose a memory number from 1 to ${personalMemories.size}.")
                else {
                    val removed = personalMemories.removeAt(index - 1)
                    LocalConversationStore.saveMemories(this, personalMemories.toList())
                    finishLocalCommand("Forgot memory ${index}: ${removed.text}")
                }
                return
            }
            spokenCommand in setOf("new chat", "start new chat", "new conversation") -> { newConversation(); finishLocalCommand("Started a new chat. Previous chats remain saved."); return }
        }
        when {
            spokenCommand in setOf("stop speaking", "stop talking", "चुप हो जाओ", "बोलना बंद करो") -> { stopSpeaking(); finishLocalCommand("Okay. Voice output stopped."); return }
            spokenCommand in setOf("stop listening", "turn off listening", "सुनना बंद करो") -> {
                startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_STOP))
                backgroundListening.value = false; listening.value = false; finishLocalCommand("Background listening stopped."); return
            }
            spokenCommand in setOf("switch to hindi", "hindi mode", "हिंदी में बोलो", "हिंदी में बात करो") -> { setLanguageMode("HINDI"); finishLocalCommand("हिंदी मोड चालू है।"); return }
            spokenCommand in setOf("switch to english", "english mode", "speak english") -> { setLanguageMode("ENGLISH"); finishLocalCommand("English mode is on."); return }
            spokenCommand in setOf("switch to hinglish", "hinglish mode") -> { setLanguageMode("HINGLISH"); finishLocalCommand("Hinglish mode is on."); return }
            spokenCommand in setOf("explain like a teacher", "teacher mode", "tutor mode") -> {
                conversationMode.value = "TUTOR"
                getSharedPreferences("jarvis_local", MODE_PRIVATE).edit().putString("conversation_mode_v1", "TUTOR").apply()
                finishLocalCommand("Tutor style selected. It applies to AI replies when a backend is connected."); return
            }
            spokenCommand in setOf("read the answer", "read that", "speak the answer", "जवाब पढ़ो") -> { speakReply(); finishLocalCommand("Reading the latest answer."); return }
            spokenCommand.startsWith("take a note ") || spokenCommand.startsWith("note ") || spokenCommand.startsWith("याद रखना ") || spokenCommand.startsWith("नोट ") -> {
                val note = when {
                    spokenCommand.startsWith("take a note ") -> spokenCommand.removePrefix("take a note ")
                    spokenCommand.startsWith("note ") -> spokenCommand.removePrefix("note ")
                    spokenCommand.startsWith("याद रखना ") -> spokenCommand.removePrefix("याद रखना ")
                    else -> spokenCommand.removePrefix("नोट ")
                }.trim()
                if (note.isNotBlank() && note.length <= 500 && quickNotes.size < 50) {
                    quickNotes.add(0, note)
                    LocalConversationStore.saveQuickNotes(this, quickNotes)
                    finishLocalCommand("Saved locally in Quick Notes.")
                } else finishLocalCommand("Could not save note. Keep it under 500 characters and make room in Quick Notes.")
                return
            }
        }

        if (spokenCommand in setOf("show notes", "list notes", "my notes", "मेरे नोट्स दिखाओ", "नोट्स दिखाओ")) {
            val notesReply = if (quickNotes.isEmpty()) {
                "You don't have any saved quick notes yet. Say: note followed by your note."
            } else {
                "YOUR SAVED NOTES (stored on this device)\n\n" +
                    quickNotes.mapIndexed { index, note -> "${index + 1}. $note" }.joinToString("\n")
            }
            finishLocalCommand(notesReply)
            return
        }
        if (spokenCommand.startsWith("delete note ")) {
            val index = spokenCommand.substringAfter("delete note ").trim().toIntOrNull()
            if (index == null || index !in 1..quickNotes.size) {
                finishLocalCommand("Choose a note number from 1 to ${quickNotes.size}.")
            } else {
                val removed = quickNotes.removeAt(index - 1)
                LocalConversationStore.saveQuickNotes(this, quickNotes)
                finishLocalCommand("Deleted note $index: $removed")
            }
            return
        }

        if (spokenCommand in setOf("quiz me", "start quiz", "flashcard", "start flashcards")) {
            startOfflineQuiz()
            return
        }
        if (spokenCommand.startsWith("quiz me ") || spokenCommand.startsWith("start quiz on ")) {
            val subject = spokenCommand.removePrefix("quiz me ").removePrefix("start quiz on ").trim()
                .removePrefix("on ").takeIf { it.isNotBlank() }
            startOfflineQuiz(subject)
            return
        }
        if (spokenCommand in setOf("next question", "next flashcard", "next card")) {
            startOfflineQuiz(activeStudySubject)
            return
        }
        if (spokenCommand in setOf("show answer", "reveal answer", "answer")) {
            val card = activeStudyCard
            if (card == null) finishLocalCommand("There is no active quiz card. Say: quiz me.")
            else finishLocalCommand("ANSWER · ${card.subject} · ${card.chapter}\n\n${card.answer}\n\nSay “got it” if you remembered, or “review again” if you need practice.")
            return
        }
        if (spokenCommand in setOf("got it", "i knew it", "remembered", "easy", "मुझे आता था", "याद था")) {
            recordActiveStudyReview(true)
            return
        }
        if (spokenCommand in setOf("review again", "didn't know", "did not know", "forgot", "need practice", "फिर से पढ़ना है")) {
            recordActiveStudyReview(false)
            return
        }
        if (spokenCommand in setOf("end quiz", "stop quiz", "finish quiz")) {
            activeStudyCard = null
            activeStudySubject = null
            finishLocalCommand("Quiz ended. Your study material remains saved offline.")
            return
        }

        if (spokenCommand.startsWith("learn from wikipedia ")) {
            val topic = cleanMessage.substringAfter("learn from wikipedia", "").trim()
            if (topic.isBlank()) {
                finishLocalCommand("Say: learn from wikipedia photosynthesis")
                return
            }
            if (!offlineLearningReady.value) {
                finishLocalCommand("The offline knowledge database is still preparing. Try again shortly.")
                return
            }
            sending.value = true
            assistantReply.value = "Collecting a free, open article…"
            val replyIndex = conversation.size
            conversation.add(ChatMessage(fromUser = false, text = assistantReply.value))
            Thread {
                val outcome = runCatching {
                    val article = FreeKnowledgeFetcher.fetchWikipedia(topic)
                    val sourceId = "wikipedia-" + article.title.lowercase(Locale.ROOT)
                        .replace(Regex("[^a-z0-9]+"), "-").trim('-').take(70)
                    val sourceText = """
                        Source: Wikipedia
                        Article: ${article.title}
                        URL: ${article.url}
                        Licence: Creative Commons Attribution-ShareAlike (CC BY-SA); see the article page for attribution history.

                        ${article.extract}
                    """.trimIndent()
                    val report = offlineLearningCoordinator.learnAndRemember(
                        sourceId = sourceId,
                        subject = "Open General Knowledge",
                        classLevel = 11,
                        chapter = "Wikipedia · ${article.title}",
                        chapterText = sourceText
                    )
                    "LEARNED AND SAVED OFFLINE\n\n${article.title}\n${article.extract}\n\nSource: ${article.url}\nLicence: CC BY-SA (Wikipedia).\n\nSaved ${report.storedChunks} searchable chunks on this device. You can now disconnect from the internet and ask JARVIS about this article. This is a sourced summary, not full AI model training."
                }
                runOnUiThread {
                    sending.value = false
                    val reply = outcome.getOrElse { "I couldn't learn that article: ${it.message ?: "source unavailable"}. No content was saved." }
                    assistantReply.value = reply
                    brainStatus.value = if (outcome.isSuccess) "OPEN KNOWLEDGE · SAVED OFFLINE" else "OPEN KNOWLEDGE · ERROR"
                    if (replyIndex in conversation.indices) conversation[replyIndex] = ChatMessage(fromUser = false, text = reply)
                    persistConversation()
                    if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(reply)
                }
            }.start()
            return
        }

        if (spokenCommand in setOf("neet knowledge status", "neet status", "offline neet status")) {
            val statusReply = if (!offlineLearningReady.value) {
                "Offline NEET library is still being prepared on this device. Please try again in a moment."
            } else {
                val chapters = offlineLearningCoordinator.learnedSourceIds()
                "OFFLINE KNOWLEDGE LIBRARY\n${chapters.size} sources indexed\n${offlineLearningCoordinator.storedKnowledgeChunkCount()} searchable knowledge chunks\n\n" +
                    chapters.joinToString("\n") { if (it == "general-reference-core-v1") "General Reference" else it.substringAfter("neet11-physics-").replace("-", " ").replaceFirstChar { ch -> ch.uppercase() } } +
                    "\n\nCurrently available: a compact General Reference pack (maths, physics, chemistry, biology, earth/space, computing and general science), plus four Class 11 Physics chapters. This is a starter library, not an exhaustive encyclopedia or complete NCERT collection."
            }
            finishLocalCommand(statusReply)
            return
        }

        // Explicit utility commands are handled locally before any backend check or network call.
        val offlineResult = OfflineAssistant.handle(cleanMessage)
        if (offlineResult != null) {
            assistantReply.value = offlineResult
            brainStatus.value = "OFFLINE TOOLS"
            conversation.add(ChatMessage(fromUser = false, text = offlineResult))
            if (conversation.size > 100) conversation.removeAt(0)
            persistConversation()
            if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(offlineResult)
            return
        }

        // General-purpose conversational intents run fully on-device before knowledge lookup.
        val conversationReply = if (OfflineConversationEngine.isStudyRequest(cleanMessage)) null else OfflineConversationEngine.respond(
            input = cleanMessage,
            languageMode = languageMode.value,
            recentMessages = recentContext
        )
        if (conversationReply != null) {
            assistantReply.value = conversationReply
            brainStatus.value = "OFFLINE CONVERSATION"
            conversation.add(ChatMessage(fromUser = false, text = conversationReply))
            if (conversation.size > 100) conversation.removeAt(0)
            persistConversation()
            if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(conversationReply)
            return
        }

        if (backendUrl.value.isBlank() || backendToken.value.isBlank()) {
            sending.value = true
            assistantReply.value = if (offlineLearningReady.value) "Searching local knowledge…" else "Preparing local knowledge…"
            val pendingReplyIndex = conversation.size
            conversation.add(ChatMessage(fromUser = false, text = assistantReply.value))
            Thread {
                val previousStudyQuestion = conversation.dropLast(1).lastOrNull { it.fromUser }?.text
                val retrievalQuery = OfflineQueryIntelligence.resolveFollowUp(cleanMessage, previousStudyQuestion)
                val hits = if (offlineLearningReady.value) runCatching { offlineLearningCoordinator.search(retrievalQuery, 4) }.getOrDefault(emptyList()) else emptyList()
                val learnedArticle = if (hits.isEmpty() && offlineLearningReady.value) runCatching {
                    val topic = cleanMessage.replace(Regex("(?i)^(what is|who is|tell me about|explain|define|describe)\\s+"), "").trim().take(120)
                    if (topic.length < 3) null else FreeKnowledgeFetcher.fetchWikipedia(topic)
                }.getOrNull() else null
                val learnReport = learnedArticle?.let { article ->
                    runCatching {
                        val sourceText = """
                            Source: Wikipedia
                            Article: ${article.title}
                            URL: ${article.url}
                            Licence: Creative Commons Attribution-ShareAlike (CC BY-SA); see the article page for attribution history.

                            ${article.extract}
                        """.trimIndent()
                        offlineLearningCoordinator.learnAndRemember(
                            sourceId = "wikipedia-" + article.title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(70),
                            subject = "Open General Knowledge",
                            classLevel = 0,
                            chapter = "Wikipedia · ${article.title}",
                            chapterText = sourceText
                        )
                    }.getOrNull()
                }
                val localReply = when {
                    hits.isNotEmpty() -> OfflineTutorEngine.teach(cleanMessage, hits)
                    learnedArticle != null && learnReport != null -> "AUTOMATICALLY LEARNED AND SAVED OFFLINE\\n\\n${learnedArticle.title}\\n\\n${learnedArticle.extract}\\n\\nSource: ${learnedArticle.url}\\nLicence: Wikipedia CC BY-SA. JARVIS saved this source for future offline search."
                    !offlineLearningReady.value -> "JARVIS's local knowledge library is still preparing. Please try again shortly."
                    learnedArticle != null -> "I found ${learnedArticle.title}, but couldn't save it to local memory."
                    else -> "I couldn't find a reliable match in the local library or the approved free source. Try a more specific question, or connect an AI backend for broader reasoning."
                }
                runOnUiThread {
                    sending.value = false
                    assistantReply.value = localReply
                    brainStatus.value = when {
                        hits.isNotEmpty() -> "LOCAL KNOWLEDGE"
                        learnedArticle != null && learnReport != null -> "AUTO-LEARNED · SAVED OFFLINE"
                        else -> "KNOWLEDGE SEARCH"
                    }
                    if (pendingReplyIndex in conversation.indices) conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = localReply)
                    persistConversation()
                    if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(localReply)
                }
            }.start()
            return
        }
        sending.value = true
        assistantReply.value = "JARVIS is thinking…"
        if (conversation.size >= 100) conversation.removeAt(0)
        val pendingReplyIndex = conversation.size
        conversation.add(ChatMessage(fromUser = false, text = "JARVIS is thinking…"))
        persistConversation()
        val useWebSearch = webSearchEnabled.value
        ChatApi.send(
            baseUrl = backendUrl.value,
            message = cleanMessage,
            webSearch = useWebSearch,
            languageMode = languageMode.value,
            conversationMode = conversationMode.value,
            bearerToken = backendToken.value,
            history = recentContext,
            memoryContext = personalMemories.take(30).joinToString("\n") { it.text }
        ) { result ->
            runOnUiThread {
                sending.value = false
                val response = result.getOrElse { error ->
                    if (!OfflineConversationEngine.isStudyRequest(cleanMessage)) {
                        val reply = "AI connection failed. Please try again."
                        brainStatus.value = "AI SERVICE UNAVAILABLE"
                        assistantReply.value = reply
                        if (pendingReplyIndex in conversation.indices) conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = reply)
                        persistConversation()
                        if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(reply)
                        return@runOnUiThread
                    }
                    brainStatus.value = "UNAVAILABLE · CHECKING STUDY LIBRARY"
                    Thread {
                        val hits = if (offlineLearningReady.value) runCatching { offlineLearningCoordinator.search(cleanMessage, 4) }.getOrDefault(emptyList()) else emptyList()
                        val reply = if (hits.isNotEmpty()) {
                            "AI SERVICE UNAVAILABLE · OFFLINE NEET KNOWLEDGE\n\n" +
                                hits.take(3).joinToString("\n\n") { hit ->
                                    "${if (hit.classLevel == 0) "[${hit.subject} · ${hit.chapter}]" else "[Class ${hit.classLevel} ${hit.subject} · ${hit.chapter}]"}\n" + hit.text.take(720)
                                } +
                                "\n\nRetrieved from the on-device study pack. This is not a generated full explanation."
                        } else {
                            "AI connection failed; no match was found in the offline study library."
                        }
                        runOnUiThread {
                            assistantReply.value = reply
                            brainStatus.value = if (hits.isNotEmpty()) "OFFLINE NEET KNOWLEDGE" else "UNAVAILABLE"
                            conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = reply)
                            persistConversation()
                            if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(reply)
                        }
                    }.start()
                    return@runOnUiThread
                }
                brainStatus.value = when {
                    response.provider == "local" && response.fallback -> "LOCAL AI · FALLBACK"
                    response.provider == "local" -> "LOCAL AI"
                    else -> "CLOUD AI"
                } + " · " + response.skill.uppercase() +
                    if (response.skillAvailable) "" else " · NOT CONNECTED"
                assistantReply.value = response.reply
                conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = response.reply, sources = response.sources)
                persistConversation()
                if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(response.reply)
            }
        }
    }
    private fun startOfflineQuiz(subjectQuery: String? = null) {
        if (!offlineLearningReady.value) {
            finishLocalCommand("The offline study library is still preparing. Try again shortly.")
            return
        }
        val card = runCatching { offlineLearningCoordinator.randomReviewCard(subjectQuery) }.getOrNull()
        if (card == null) {
            activeStudyCard = null
            activeStudySubject = null
            val subjectLabel = subjectQuery?.let { " for $it" }.orEmpty()
            finishLocalCommand("No saved review cards$subjectLabel yet. Import or learn study material first.")
            return
        }
        activeStudyCard = card
        activeStudySubject = card.subject
        finishLocalCommand("OFFLINE QUICK QUIZ · ${card.subject} · ${card.chapter}\n\nQUESTION\n${card.prompt}\n\nSay “show answer” when ready, then “got it” or “review again”.")
    }

    private fun recordActiveStudyReview(recalled: Boolean) {
        val card = activeStudyCard
        if (card == null) {
            finishLocalCommand("No active flashcard to review. Say quiz me first.")
            return
        }
        val coordinator = OfflineLearningCoordinator(this)
        try {
            coordinator.recordReview(card, recalled)
            val result = if (recalled) "Marked as remembered. I'll bring it back later for revision."
                else "Added to your short-term review queue. You'll see it again soon."
            activeStudyCard = null
            finishLocalCommand(result + " Say next question to continue.")
        } catch (_: Exception) {
            finishLocalCommand("I couldn't save the review result. The card is still available.")
        } finally {
            coordinator.close()
        }
    }

    private fun setLanguageMode(mode: String) {
        languageMode.value = mode
        getSharedPreferences("jarvis_local", MODE_PRIVATE).edit().putString("language_mode_v1", mode).apply()
        if (backgroundListening.value) startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_START).putExtra(BackgroundVoiceService.EXTRA_LANGUAGE, mode))
    }

    private fun finishLocalCommand(reply: String) {
        assistantReply.value = reply
        brainStatus.value = "OFFLINE COMMAND"
        conversation.add(ChatMessage(fromUser = false, text = reply))
        if (conversation.size > 100) conversation.removeAt(0)
        persistConversation()
        if (autoSpeakEnabled.value || voiceConversationActive.value) speakText(reply)
    }

    private fun clearConversation() {
        if (sending.value) return
        val remaining = savedSessions.filterNot { it.id == activeSessionId }
        runCatching { LocalConversationStore.saveSessions(this, remaining) }
            .onSuccess {
                savedSessions.clear()
                savedSessions.addAll(remaining)
                conversation.clear()
                activeSessionId = java.util.UUID.randomUUID().toString()
                transcript.value = ""
                assistantReply.value = "This chat was cleared. Other saved chats remain in History."
            }
            .onFailure {
                assistantReply.value = "Could not clear this chat: " + (it.message ?: "storage error")
            }
    }

    private fun persistConversation() {
        if (conversation.isEmpty()) return
        val title = conversation.firstOrNull { it.fromUser }?.text.orEmpty()
            .replace(Regex("\\s+"), " ").take(52).ifBlank { "New chat" }
        val updated = LocalConversationStore.SavedSession(activeSessionId, title, System.currentTimeMillis(), conversation.toList())
        val index = savedSessions.indexOfFirst { it.id == activeSessionId }
        if (index >= 0) savedSessions[index] = updated else savedSessions.add(updated)
        savedSessions.sortByDescending { it.updatedAt }
        while (savedSessions.size > 30) savedSessions.removeAt(savedSessions.lastIndex)
        runCatching { LocalConversationStore.saveSessions(this, savedSessions.toList()) }
            .onFailure { assistantReply.value = "I couldn't securely save chat history. ${it.message ?: "Please try again."}" }
    }

    private fun loadConversationSessions() {
        runCatching { LocalConversationStore.loadSessions(this) }
            .onSuccess { sessions ->
                savedSessions.addAll(sessions.sortedByDescending { it.updatedAt })
                val current = sessions.maxByOrNull { it.updatedAt }
                if (current != null) {
                    activeSessionId = current.id
                    conversation.addAll(current.messages)
                    current.messages.lastOrNull { !it.fromUser }?.let { assistantReply.value = it.text }
                }
            }
            .onFailure { assistantReply.value = "Saved chats couldn't be opened securely. Their stored data has been preserved." }
    }

    private fun newConversation() {
        if (sending.value) return
        persistConversation()
        conversation.clear()
        activeSessionId = java.util.UUID.randomUUID().toString()
        transcript.value = ""
        assistantReply.value = "New chat. What would you like to talk about?"
    }

    private fun openConversation(id: String) {
        if (sending.value || id == activeSessionId) return
        persistConversation()
        val target = savedSessions.firstOrNull { it.id == id } ?: return
        conversation.clear()
        conversation.addAll(target.messages)
        activeSessionId = target.id
        assistantReply.value = target.messages.lastOrNull { !it.fromUser }?.text ?: "Chat restored."
        transcript.value = ""
    }

    private fun showPersonalMemories() {
        val reply = if (personalMemories.isEmpty()) {
            "I haven't saved personal memories yet. Say: remember that I prefer short Hinglish explanations."
        } else {
            "JARVIS PERSONAL MEMORY · SAVED ON THIS DEVICE\n\n" +
                personalMemories.mapIndexed { index, memory -> "${index + 1}. ${memory.text}" }.joinToString("\n") +
                "\n\nSay “forget memory 2” to remove one."
        }
        finishLocalCommand(reply)
    }

    private fun savePersonalMemory(text: String) {
        val clean = text.trim().take(500)
        if (clean.isBlank()) { finishLocalCommand("Tell me what you want me to remember."); return }
        if (personalMemories.any { it.text.equals(clean, ignoreCase = true) }) {
            finishLocalCommand("I already have that memory saved."); return
        }
        if (personalMemories.size >= 100) { finishLocalCommand("Memory is full (100 items). Say “forget memory N” to make room."); return }
        personalMemories.add(0, LocalConversationStore.SavedMemory(java.util.UUID.randomUUID().toString(), clean, System.currentTimeMillis()))
        LocalConversationStore.saveMemories(this, personalMemories.toList())
        finishLocalCommand("Saved to encrypted JARVIS memory on this device. Ask “what do you remember about me?” or say “forget memory 1”.")
    }
    private fun speakReply() {
        // SAY is an explicit request to read the complete answer; automatic replies stay concise.
        speakText(assistantReply.value, concise = false)
    }

    private fun stopSpeaking() {
        pendingSpeech = null
        textToSpeech?.stop()
        speaking.value = false
        if (backgroundListening.value) {
            startService(Intent(this, BackgroundVoiceService::class.java)
                .setAction(BackgroundVoiceService.ACTION_INTERRUPT)
                .putExtra(BackgroundVoiceService.EXTRA_LANGUAGE, languageMode.value))
        } else {
            resumeVoiceConversationIfActive()
        }
    }

    private fun startResearch() {
        val topic = transcript.value.trim()
        webSearchEnabled.value = true
        conversationMode.value = "RESEARCH"
        getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
            .putBoolean("web_search_v1", true)
            .putString("conversation_mode_v1", "RESEARCH")
            .apply()
        val researchRequest = if (topic.isBlank()) {
            "Research the latest developments in artificial intelligence. Compare reliable sources, verify key claims, and provide source links."
        } else {
            "Research this topic: $topic. Compare multiple reliable sources, verify key claims, explain important disagreements or uncertainty, and provide source links."
        }
        sendMessage(researchRequest)
    }

    private fun speakText(text: String, concise: Boolean = true) {
        val spokenText = if (concise) VoiceReplyPolicy.conciseForSpeech(text) else text
        if (spokenText.isBlank()) return
        if (voiceConversationActive.value) pauseVoiceConversationListening()
        val engine = textToSpeech
        if (ttsReady && engine != null) {
            val speechLocale = JarvisVoiceProfile.preferredLocale(
                languageMode.value, spokenText, classicJarvisVoice.value
            )
            val availability = JarvisVoiceProfile.configure(engine, speechLocale, classicJarvisVoice.value)
            if (availability < TextToSpeech.LANG_AVAILABLE) {
                engine.setLanguage(Locale.getDefault())
            }
            speaking.value = true
            engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "jarvis-current-reply")
        } else {
            pendingSpeech = spokenText
        }
    }

    private fun toggleBackgroundListening() {
        if (backgroundListening.value) {
            voiceConversationActive.value = false;
            startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_STOP))
            backgroundListening.value = false; listening.value = false
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingBackgroundStart = true; permissionLauncher.launch(Manifest.permission.RECORD_AUDIO); return
        }
        requestBackgroundNotificationPermission()
    }

    private fun requestBackgroundNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else startBackgroundVoiceService()
    }

    private fun startBackgroundVoiceService() {
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            assistantReply.value = "No Android speech recognition service is available on this device."; return
        }
        voiceConversationActive.value = true
        val serviceIntent = Intent(this, BackgroundVoiceService::class.java)
            .setAction(BackgroundVoiceService.ACTION_START)
            .putExtra(BackgroundVoiceService.EXTRA_LANGUAGE, languageMode.value)
        try {
            ContextCompat.startForegroundService(this, serviceIntent)
            backgroundListening.value = true; listening.value = true
            assistantReply.value = "Background listening is on. Use the persistent notification or Controls to stop it."
        } catch (error: Exception) {
            backgroundListening.value = false; listening.value = false
            assistantReply.value = "Could not start background listening: " + (error.message ?: "Android blocked the microphone service.")
        }
    }

    private fun pauseVoiceConversationListening() {
        if (voiceConversationActive.value) startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_PAUSE))
    }

    private fun resumeVoiceConversationIfActive() {
        if (voiceConversationActive.value) {
            startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_RESUME).putExtra(BackgroundVoiceService.EXTRA_LANGUAGE, languageMode.value))
            listening.value = true
        }
    }

    private fun requestVoiceInput() {
        val permission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        if (permission == PackageManager.PERMISSION_GRANTED) launchSpeechRecognition()
        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun launchSpeechRecognition() {
        if (speaking.value) stopSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            when (languageMode.value) {
                "HINDI", "HINGLISH" -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                }
                "ENGLISH" -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                }
                // AUTO leaves locale selection to the installed recognition service.
            }
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS")
        }
        try {
            listening.value = true
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            listening.value = false
            assistantReply.value = "Speech recognition isn't available on this device."
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the foreground-service state when returning to the app. The service
        // answers without restarting recognition when it is already running.
        runCatching { startService(Intent(this, BackgroundVoiceService::class.java).setAction(BackgroundVoiceService.ACTION_QUERY_STATUS)) }
    }

    override fun onDestroy() {
        textToSpeech?.stop()
        speaking.value = false
        if (voiceReceiverRegistered) { runCatching { unregisterReceiver(voiceReceiver) }; voiceReceiverRegistered = false }
        voiceConversationActive.value = false
        textToSpeech?.shutdown()
        textToSpeech = null
        if (::offlineLearningCoordinator.isInitialized) offlineLearningCoordinator.close()
        super.onDestroy()
    }
}
