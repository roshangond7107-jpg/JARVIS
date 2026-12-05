package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.JarvisHome
import java.util.Locale

data class ChatMessage(val fromUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {
    private val conversation = mutableStateListOf<ChatMessage>()
    private val transcript = mutableStateOf("")
    private val assistantReply = mutableStateOf("Ready when you are.")
    private val listening = mutableStateOf(false)
    private val sending = mutableStateOf(false)
    private val webSearchEnabled = mutableStateOf(false)
    private val autoSpeakEnabled = mutableStateOf(false)
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchSpeechRecognition()
            else assistantReply.value = "Microphone permission is needed for voice input."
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
        loadConversation()
        autoSpeakEnabled.value = getSharedPreferences("jarvis_local", MODE_PRIVATE).getBoolean("auto_speak_v1", false)
        webSearchEnabled.value = getSharedPreferences("jarvis_local", MODE_PRIVATE).getBoolean("web_search_v1", false)
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.language = Locale.getDefault()
                pendingSpeech?.let { queued ->
                    pendingSpeech = null
                    // The queued speech was explicitly requested or auto-enabled.
                    speakText(queued)
                }
            }
        }
        setContent {
            JarvisHome(
                appVersion = BuildConfig.VERSION_NAME,
                transcript = transcript.value,
                reply = assistantReply.value,
                listening = listening.value,
                sending = sending.value,
                webSearchEnabled = webSearchEnabled.value,
                onToggleWebSearch = {
                    webSearchEnabled.value = !webSearchEnabled.value
                    getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
                        .putBoolean("web_search_v1", webSearchEnabled.value).apply()
                },
                autoSpeakEnabled = autoSpeakEnabled.value,
                onToggleAutoSpeak = {
                    autoSpeakEnabled.value = !autoSpeakEnabled.value
                    if (!autoSpeakEnabled.value) pendingSpeech = null
                    getSharedPreferences("jarvis_local", MODE_PRIVATE).edit()
                        .putBoolean("auto_speak_v1", autoSpeakEnabled.value).apply()
                },
                messages = conversation,
                onTextChanged = { transcript.value = it },
                onSend = ::sendMessage,
                onMicClick = ::requestVoiceInput,
                onSpeakClick = ::speakReply,
                onClearHistory = ::clearConversation
            )
        }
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
        if (BuildConfig.JARVIS_API_BASE_URL.isBlank()) {
            val message = "Chat backend isn't configured yet. Add JARVIS_API_BASE_URL to the build settings to connect your secure server."
            assistantReply.value = message
            conversation.add(ChatMessage(fromUser = false, text = message))
            persistConversation()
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
            baseUrl = BuildConfig.JARVIS_API_BASE_URL,
            message = cleanMessage,
            webSearch = useWebSearch,
            history = recentContext
        ) { result ->
            runOnUiThread {
                sending.value = false
                val reply = result.getOrElse { error ->
                    "I couldn't reach the AI service. ${error.message ?: "Please try again."}"
                }
                assistantReply.value = reply
                conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = reply)
                persistConversation()
                if (autoSpeakEnabled.value) speakText(reply)
            }
        }
    }
    private fun clearConversation() {
        if (sending.value) return
        conversation.clear()
        transcript.value = ""
        assistantReply.value = "Ready when you are."
        runCatching { LocalConversationStore.clear(this) }
            .onFailure { assistantReply.value = "Could not clear saved history: ${it.message ?: "storage error"}" }
    }

    private fun persistConversation() {
        runCatching { LocalConversationStore.save(this, conversation.toList()) }
            .onFailure { assistantReply.value = "I couldn't securely save this conversation. ${it.message ?: "Please try again."}" }
    }

    private fun loadConversation() {
        runCatching { LocalConversationStore.load(this) }
            .onSuccess { restored ->
                conversation.addAll(restored)
                conversation.lastOrNull { !it.fromUser }?.let { assistantReply.value = it.text }
            }
            .onFailure {
                // Keep the encrypted record intact if the Keystore key is unavailable or data is invalid.
                assistantReply.value = "Saved conversation couldn't be opened securely. Its stored data has been preserved."
            }
    }
    private fun speakReply() {
        speakText(assistantReply.value)
    }

    private fun speakText(text: String) {
        val engine = textToSpeech
        if (ttsReady && engine != null) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-current-reply")
        } else {
            pendingSpeech = text
        }
    }

    private fun requestVoiceInput() {
        val permission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        if (permission == PackageManager.PERMISSION_GRANTED) launchSpeechRecognition()
        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun launchSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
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

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onDestroy()
    }
}
