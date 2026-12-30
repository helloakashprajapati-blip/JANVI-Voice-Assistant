package com.heysiri.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * Manages foreground speech-to-text capture for active assistant commands.
 * Streams live partial transcripts and normalized RMS microphone amplitude for the orb/waveform UI.
 */
class SpeechToTextManager(
    private val context: Context
) {
    interface Callbacks {
        fun onReady()
        fun onPartialResult(text: String)
        fun onFinalResult(text: String)
        fun onRmsChanged(normalizedLevel: Float)
        fun onError(message: String, errorCode: Int)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var callbacks: Callbacks? = null
    private var isListening = false

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(callbacks: Callbacks) {
        this.callbacks = callbacks
        mainHandler.post {
            if (!isAvailable()) {
                callbacks.onError(
                    "Speech recognition isn't available on this device. You can type a command below.",
                    SpeechRecognizer.ERROR_CLIENT
                )
                return@post
            }

            ensureRecognizer()
            safeCancel()
            isListening = true

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    1100L
                )
            }

            try {
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start SpeechRecognizer", e)
                isListening = false
                callbacks.onError("Could not access microphone right now.", SpeechRecognizer.ERROR_AUDIO)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            isListening = false
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
            callbacks?.onRmsChanged(0f)
        }
    }

    fun cancel() {
        mainHandler.post {
            isListening = false
            safeCancel()
            callbacks?.onRmsChanged(0f)
        }
    }

    fun release() {
        mainHandler.post {
            isListening = false
            try {
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
            callbacks = null
        }
    }

    private fun ensureRecognizer() {
        if (recognizer != null) return
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
        }
    }

    private fun safeCancel() {
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            callbacks?.onReady()
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            if (!isListening) return
            val normalized = ((rmsdB + 2f) / 11f).coerceIn(0f, 1f)
            callbacks?.onRmsChanged(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            isListening = false
            callbacks?.onRmsChanged(0f)
        }

        override fun onError(error: Int) {
            isListening = false
            callbacks?.onRmsChanged(0f)
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer was interrupted."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error while recognizing speech."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please try again."
                SpeechRecognizer.ERROR_SERVER -> "Speech service encountered an error."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the orb to speak."
                else -> "Speech recognition failed."
            }
            callbacks?.onError(message, error)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            callbacks?.onRmsChanged(0f)
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            if (text.isNotEmpty()) {
                callbacks?.onFinalResult(text)
            } else {
                callbacks?.onError("Didn't catch that. Try speaking again.", SpeechRecognizer.ERROR_NO_MATCH)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                callbacks?.onPartialResult(text)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val TAG = "SpeechToTextManager"
    }
}
