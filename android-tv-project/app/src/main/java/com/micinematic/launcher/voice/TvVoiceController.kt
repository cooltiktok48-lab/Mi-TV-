package com.micinematic.launcher.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import java.util.Locale

class TvVoiceController(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onStateChanged: (listening: Boolean, error: String?) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var micOffMode: Boolean = false
    private var languageMode: String = "MULTILINGUAL"

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    fun setMicOffMode(disabled: Boolean) {
        micOffMode = disabled
        if (disabled) stopListening()
    }

    fun setLanguageMode(mode: String) {
        languageMode = mode
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startListening() {
        if (micOffMode) {
            onStateChanged(false, "Microphone privacy mode is active. Disable Mic Off in Voice settings to use voice commands.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStateChanged(false, "On-device SpeechRecognizer service is not installed on this Android TV.")
            return
        }
        if (!hasMicPermission()) {
            onStateChanged(false, "Microphone permission (RECORD_AUDIO) is required before listening.")
            return
        }

        stopListening()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onStateChanged(true, null)
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() = onStateChanged(false, null)
                override fun onError(error: Int) =
                    onStateChanged(false, "Voice recognition error code $error. Verify TV remote microphone pairing.")
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    onStateChanged(false, null)
                    if (spoken.isNotBlank()) onFinalResult(spoken)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) onPartialResult(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val langTag = when (languageMode) {
                "HI" -> "hi-IN"
                "KN" -> "kn-IN"
                "GU" -> "gu-IN"
                "EN" -> "en-IN"
                else -> Locale.getDefault().toLanguageTag()
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            }
            startListening(intent)
        }
    }

    fun stopListening() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        onStateChanged(false, null)
    }

    fun speak(message: String, speechRate: Float) {
        tts?.setSpeechRate(speechRate.coerceIn(0.7f, 1.4f))
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "mi_voice_reply")
    }

    fun release() {
        stopListening()
        tts?.shutdown()
    }
}
