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
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.JarvisHome
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: JarvisViewModel by viewModels()
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchSpeechRecognition()
            else viewModel.setStatus("Microphone permission is needed for voice input.")
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.setListening(false)
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.setTranscript(spoken)
                viewModel.sendMessage(spoken)
            } else {
                viewModel.setStatus("I didn't catch that. You can try again.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.language = Locale.getDefault()
                pendingSpeech?.let { queued ->
                    pendingSpeech = null
                    speakText(queued)
                }
            }
        }
        setContent {
            LaunchedEffect(viewModel.autoSpeakRequest.value) {
                viewModel.autoSpeakRequest.value?.let { text ->
                    speakText(text)
                    viewModel.consumeAutoSpeakRequest()
                }
            }
            JarvisHome(
                transcript = viewModel.transcript.value,
                reply = viewModel.assistantReply.value,
                listening = viewModel.listening.value,
                sending = viewModel.sending.value,
                webSearchEnabled = viewModel.webSearchEnabled.value,
                onToggleWebSearch = viewModel::toggleWebSearch,
                autoSpeakEnabled = viewModel.autoSpeakEnabled.value,
                onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                messages = viewModel.conversation,
                canRetry = viewModel.canRetry.value,
                onRetry = viewModel::retryLastMessage,
                onTextChanged = viewModel::setTranscript,
                onSend = viewModel::sendMessage,
                onMicClick = ::requestVoiceInput,
                onSpeakClick = { speakText(viewModel.assistantReply.value) },
                onClearHistory = viewModel::clearConversation
            )
        }
    }

    private fun speakText(text: String) {
        if (text.isBlank()) return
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
            viewModel.setListening(true)
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            viewModel.setListening(false)
            viewModel.setStatus("Speech recognition isn't available on this device.")
        }
    }

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onDestroy()
    }
}
