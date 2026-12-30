package com.heysiri.assistant.wakeword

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
 * Default [WakeWordDetector] powered by Android's [SpeechRecognizer] running in a
 * guarded, main-thread restart loop. Detects the wake phrase both from partial results
 * (low latency) and final results.
 */
class SpeechWakeWordDetector(
    private val context: Context
) : WakeWordDetector {

    override var onWakeWordDetected: ((trailingCommand: String?) -> Unit)? = null
    override var onAudioLevelChanged: ((level: Float) -> Unit)? = null
    override var onStatusChanged: ((isListening: Boolean, statusMessage: String?) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isRunning = false
    private var isPaused = false
    private var isTriggerDispatchedForSession = false
    private var consecutiveErrors = 0

    private val restartRunnable = Runnable {
        if (isRunning && !isPaused) {
            beginListeningSession()
        }
    }

    override fun start() {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onStatusChanged?.invoke(false, "Speech recognition service unavailable on device")
                return@post
            }
            isRunning = true
            isPaused = false
            consecutiveErrors = 0
            ensureRecognizer()
            beginListeningSession()
        }
    }

    override fun pause() {
        mainHandler.post {
            isPaused = true
            mainHandler.removeCallbacks(restartRunnable)
            safeCancel()
            onAudioLevelChanged?.invoke(0f)
            onStatusChanged?.invoke(false, "Paused while active")
        }
    }

    override fun resume() {
        mainHandler.post {
            if (!isRunning) return@post
            isPaused = false
            consecutiveErrors = 0
            scheduleRestart(delayMs = 350L)
        }
    }

    override fun stop() {
        mainHandler.post {
            isRunning = false
            isPaused = false
            mainHandler.removeCallbacks(restartRunnable)
            safeCancel()
            onAudioLevelChanged?.invoke(0f)
            onStatusChanged?.invoke(false, "Stopped")
        }
    }

    override fun release() {
        mainHandler.post {
            isRunning = false
            isPaused = false
            mainHandler.removeCallbacks(restartRunnable)
            try {
                speechRecognizer?.destroy()
            } catch (e: Exception) {
                Log.w(TAG, "Error destroying SpeechRecognizer", e)
            }
            speechRecognizer = null
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
        }
    }

    private fun beginListeningSession() {
        if (!isRunning || isPaused) return
        ensureRecognizer()
        isTriggerDispatchedForSession = false

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                900L
            )
        }

        try {
            speechRecognizer?.startListening(intent)
            onStatusChanged?.invoke(true, "Listening for \"Janvi\"")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start wake-word session", e)
            scheduleRestart(delayMs = 1200L)
        }
    }

    private fun safeCancel() {
        try {
            speechRecognizer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling SpeechRecognizer", e)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (isRunning && !isPaused) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun evaluateCandidates(candidates: List<String>?, isFinal: Boolean) {
        if (isTriggerDispatchedForSession || candidates.isNullOrEmpty()) return

        for (candidate in candidates) {
            val result = WakeWordMatcher.match(candidate)
            if (result.matched) {
                isTriggerDispatchedForSession = true
                isPaused = true
                mainHandler.removeCallbacks(restartRunnable)
                safeCancel()
                onAudioLevelChanged?.invoke(0f)
                onWakeWordDetected?.invoke(result.trailingCommand)
                return
            }
        }

        if (isFinal) {
            scheduleRestart(delayMs = 250L)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            onStatusChanged?.invoke(true, "Listening for \"Janvi\"")
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            if (isPaused || !isRunning) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            onAudioLevelChanged?.invoke(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            onAudioLevelChanged?.invoke(0f)
        }

        override fun onError(error: Int) {
            onAudioLevelChanged?.invoke(0f)
            if (!isRunning || isPaused || isTriggerDispatchedForSession) return

            val delayMs = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrors = 0
                    350L
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    consecutiveErrors++
                    safeCancel()
                    (600L * consecutiveErrors.coerceAtMost(5))
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    isRunning = false
                    onStatusChanged?.invoke(false, "Microphone permission required")
                    return
                }
                else -> {
                    consecutiveErrors++
                    (800L * consecutiveErrors.coerceAtMost(6))
                }
            }

            if (error == SpeechRecognizer.ERROR_CLIENT || consecutiveErrors >= 4) {
                try {
                    speechRecognizer?.destroy()
                } catch (_: Exception) {
                }
                speechRecognizer = null
                consecutiveErrors = 0
            }

            scheduleRestart(delayMs)
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            evaluateCandidates(matches, isFinal = true)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            evaluateCandidates(matches, isFinal = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val TAG = "SpeechWakeWordDetector"
    }
}
