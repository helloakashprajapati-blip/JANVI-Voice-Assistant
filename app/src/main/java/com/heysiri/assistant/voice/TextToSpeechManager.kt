package com.heysiri.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * Natural-sounding [TextToSpeech] wrapper that prefers higher-quality local neural/network
 * voices when available and publishes speaking start/end callbacks for UI & wake-word coordination.
 */
class TextToSpeechManager(
    context: Context,
    private val onSpeakingStarted: () -> Unit = {},
    private val onSpeakingFinished: () -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingUtterance: Pair<String, (() -> Unit)?>? = null
    private val completionCallbacks = mutableMapOf<String, () -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    configureEngine()
                    isReady = true
                    pendingUtterance?.let { (text, onDone) ->
                        pendingUtterance = null
                        speak(text, onDone)
                    }
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status $status")
                }
            }
        }
    }

    private fun configureEngine() {
        val engine = tts ?: return
        val locale = Locale.getDefault()
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }

        // Prefer a smooth, high-quality voice matching the current language.
        val preferredVoice = pickBestVoice(engine.voices, locale)
        if (preferredVoice != null) {
            engine.voice = preferredVoice
        }

        engine.setPitch(1.02f)
        engine.setSpeechRate(1.02f)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { onSpeakingStarted() }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    onSpeakingFinished()
                    utteranceId?.let { completionCallbacks.remove(it)?.invoke() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    onSpeakingFinished()
                    utteranceId?.let { completionCallbacks.remove(it)?.invoke() }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    onSpeakingFinished()
                    utteranceId?.let { completionCallbacks.remove(it)?.invoke() }
                }
            }
        })
    }

    private fun pickBestVoice(voices: Set<Voice>?, locale: Locale): Voice? {
        if (voices.isNullOrEmpty()) return null
        val languageMatches = voices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true)
        }
        val pool = languageMatches.ifEmpty {
            voices.filter { it.locale.language.equals("en", ignoreCase = true) }
        }
        if (pool.isEmpty()) return null

        return pool.maxByOrNull { voice ->
            var score = voice.quality
            if (!voice.isNetworkConnectionRequired) score += 20
            if (voice.locale.country.equals(locale.country, ignoreCase = true)) score += 30
            if (voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true) {
                score -= 1000
            }
            score
        }
    }

    fun speak(text: String, onComplete: (() -> Unit)? = null) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            onComplete?.invoke()
            return
        }

        mainHandler.post {
            val engine = tts
            if (!isReady || engine == null) {
                pendingUtterance = cleaned to onComplete
                return@post
            }

            val utteranceId = UUID.randomUUID().toString()
            if (onComplete != null) {
                completionCallbacks[utteranceId] = onComplete
            }
            engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stop() {
        mainHandler.post {
            pendingUtterance = null
            completionCallbacks.clear()
            tts?.stop()
            onSpeakingFinished()
        }
    }

    fun release() {
        mainHandler.post {
            pendingUtterance = null
            completionCallbacks.clear()
            tts?.stop()
            tts?.shutdown()
            tts = null
            isReady = false
        }
    }

    private companion object {
        const val TAG = "TextToSpeechManager"
    }
}
