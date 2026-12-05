package com.jarvis.assistant

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("jarvis_local", 0)

    val conversation = mutableStateListOf<ChatMessage>()
    val transcript = mutableStateOf("")
    val assistantReply = mutableStateOf("Ready when you are.")
    val listening = mutableStateOf(false)
    val sending = mutableStateOf(false)
    val webSearchEnabled = mutableStateOf(false)
    val autoSpeakEnabled = mutableStateOf(false)
    val canRetry = mutableStateOf(false)
    val autoSpeakRequest = mutableStateOf<String?>(null)

    init {
        loadConversation()
        autoSpeakEnabled.value = preferences.getBoolean("auto_speak_v1", false)
        webSearchEnabled.value = preferences.getBoolean("web_search_v1", false)
        canRetry.value = BuildConfig.JARVIS_API_BASE_URL.isNotBlank() &&
            (preferences.getString("retry_message_v1", null) != null ||
                conversation.lastOrNull()?.fromUser == true)
    }

    fun setTranscript(value: String) { transcript.value = value }
    fun setListening(value: Boolean) { listening.value = value }
    fun setStatus(value: String) { assistantReply.value = value }
    fun toggleWebSearch() {
        webSearchEnabled.value = !webSearchEnabled.value
        preferences.edit().putBoolean("web_search_v1", webSearchEnabled.value).apply()
    }

    fun toggleAutoSpeak() {
        autoSpeakEnabled.value = !autoSpeakEnabled.value
        if (!autoSpeakEnabled.value) autoSpeakRequest.value = null
        preferences.edit().putBoolean("auto_speak_v1", autoSpeakEnabled.value).apply()
    }

    fun sendMessage(message: String) = sendMessageInternal(message, appendUser = true)

    fun retryLastMessage() {
        if (sending.value || BuildConfig.JARVIS_API_BASE_URL.isBlank()) return
        val retryText = preferences.getString("retry_message_v1", null)
            ?: conversation.lastOrNull { it.fromUser }?.text
            ?: return
        if (conversation.lastOrNull()?.fromUser == false) conversation.removeAt(conversation.lastIndex)
        sendMessageInternal(retryText, appendUser = false)
    }

    private fun sendMessageInternal(message: String, appendUser: Boolean) {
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

        if (appendUser) {
            conversation.add(ChatMessage(fromUser = true, text = cleanMessage))
            trimConversation()
            transcript.value = ""
            persistConversation()
        }

        if (BuildConfig.JARVIS_API_BASE_URL.isBlank()) {
            val messageText = "Chat backend isn't configured yet. Add JARVIS_API_BASE_URL to the build settings to connect your secure server."
            assistantReply.value = messageText
            conversation.add(ChatMessage(fromUser = false, text = messageText))
            trimConversation()
            canRetry.value = false
            persistConversation()
            return
        }

        val recentContext = conversation.dropLast(1).takeLast(20)
        sending.value = true
        canRetry.value = false
        assistantReply.value = "JARVIS is thinking…"
        conversation.add(ChatMessage(fromUser = false, text = "JARVIS is thinking…"))
        trimConversation()
        val pendingReplyIndex = conversation.lastIndex
        persistConversation()
        val useWebSearch = webSearchEnabled.value

        viewModelScope.launch {
            val result = try {
                Result.success(
                    ChatApi.send(
                        baseUrl = BuildConfig.JARVIS_API_BASE_URL,
                        message = cleanMessage,
                        webSearch = useWebSearch,
                        history = recentContext
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
            sending.value = false
            val reply = result.getOrElse { error ->
                "I couldn't reach the AI service. ${error.message ?: "Please try again."}"
            }
            assistantReply.value = reply
            if (pendingReplyIndex in conversation.indices) {
                conversation[pendingReplyIndex] = ChatMessage(fromUser = false, text = reply)
            } else {
                conversation.add(ChatMessage(fromUser = false, text = reply))
            }
            trimConversation()
            canRetry.value = result.isFailure
            if (result.isFailure) {
                preferences.edit().putString("retry_message_v1", cleanMessage).apply()
            } else {
                preferences.edit().remove("retry_message_v1").apply()
            }
            persistConversation()
            if (result.isSuccess && autoSpeakEnabled.value) autoSpeakRequest.value = reply
        }
    }

    fun consumeAutoSpeakRequest() { autoSpeakRequest.value = null }

    fun clearConversation() {
        if (sending.value) return
        conversation.clear()
        transcript.value = ""
        assistantReply.value = "Ready when you are."
        canRetry.value = false
        preferences.edit().remove("conversation_v1").remove("retry_message_v1").apply()
    }

    private fun trimConversation() {
        while (conversation.size > MAX_MESSAGES) conversation.removeAt(0)
    }

    private fun persistConversation() {
        val history = JSONArray()
        conversation.takeLast(MAX_MESSAGES)
            .filter { it.text != "JARVIS is thinking…" }
            .forEach { message ->
                history.put(JSONObject().apply {
                    put("fromUser", message.fromUser)
                    put("text", message.text.take(8_000))
                })
            }
        preferences.edit().putString("conversation_v1", history.toString()).apply()
    }

    private fun loadConversation() {
        val saved = preferences.getString("conversation_v1", null) ?: return
        try {
            val history = JSONArray(saved)
            val start = (history.length() - MAX_MESSAGES).coerceAtLeast(0)
            for (index in start until history.length()) {
                val item = history.getJSONObject(index)
                val text = item.optString("text").take(8_000)
                if (text.isNotBlank() && text != "JARVIS is thinking…") {
                    conversation.add(ChatMessage(item.optBoolean("fromUser"), text))
                }
            }
            conversation.lastOrNull { !it.fromUser }?.let { assistantReply.value = it.text }
        } catch (_: Exception) {
            preferences.edit().remove("conversation_v1").apply()
            conversation.clear()
        }
    }

    private companion object { const val MAX_MESSAGES = 100 }
}
