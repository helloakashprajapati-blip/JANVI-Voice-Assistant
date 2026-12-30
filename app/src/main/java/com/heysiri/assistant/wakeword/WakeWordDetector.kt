package com.heysiri.assistant.wakeword

/**
 * Pluggable contract for wake-word detection.
 *
 * The default implementation ([SpeechWakeWordDetector]) uses Android's built-in
 * [android.speech.SpeechRecognizer] in a continuous restart loop with fuzzy phrase matching
 * so the app works immediately without API keys or external binary models.
 *
 * To upgrade to an always-on offline engine (e.g., Vosk or Picovoice Porcupine):
 * 1. Implement this interface using `SpeechService` (Vosk) or `PorcupineManager` (Porcupine).
 * 2. Swap the instance inside [com.heysiri.assistant.service.WakeWordService].
 */
interface WakeWordDetector {
    /** Called when the wake phrase is heard; [trailingCommand] holds any inline command text. */
    var onWakeWordDetected: ((trailingCommand: String?) -> Unit)?

    /** Called periodically with normalized microphone level (0f..1f). */
    var onAudioLevelChanged: ((level: Float) -> Unit)?

    /** Called when the detector enters/exits active monitoring or encounters an error. */
    var onStatusChanged: ((isListening: Boolean, statusMessage: String?) -> Unit)?

    fun start()
    fun pause()
    fun resume()
    fun stop()
    fun release()
}
