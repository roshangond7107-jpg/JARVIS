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
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.JarvisHome
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val transcript = mutableStateOf("")
    private val assistantReply = mutableStateOf("Ready when you are.")
    private val listening = mutableStateOf(false)
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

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
                assistantReply.value = "Voice input received. AI connection is the next milestone."
            } else {
                assistantReply.value = "I didn't catch that. You can try again."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) textToSpeech?.language = Locale.getDefault()
        }
        setContent {
            JarvisHome(
                transcript = transcript.value,
                reply = assistantReply.value,
                listening = listening.value,
                onTextChanged = { transcript.value = it },
                onSend = { message ->
                    transcript.value = message
                    assistantReply.value = if (message.isBlank()) {
                        "Tell me what you need."
                    } else {
                        "JARVIS interface is online. AI backend integration is the next milestone."
                    }
                },
                onMicClick = ::requestVoiceInput,
                onSpeakClick = ::speakReply
            )
        }
    }

    private fun speakReply() {
        val engine = textToSpeech
        if (ttsReady && engine != null) {
            engine.speak(assistantReply.value, TextToSpeech.QUEUE_FLUSH, null, "jarvis-current-reply")
        } else {
            assistantReply.value = "Speech output is still initializing. Try again in a moment."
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
