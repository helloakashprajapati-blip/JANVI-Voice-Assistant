package com.heysiri.assistant.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared in-process state hub connecting [com.heysiri.assistant.MainActivity],
 * [com.heysiri.assistant.service.WakeWordService], and
 * [com.heysiri.assistant.service.FloatingOverlayService].
 */
object AssistantRepository {

    private val _state = MutableStateFlow(AssistantState.IDLE)
    val state: StateFlow<AssistantState> = _state.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _assistantReply = MutableStateFlow("")
    val assistantReply: StateFlow<String> = _assistantReply.asStateFlow()

    private val _activeCard = MutableStateFlow<QuickAnswerCardData?>(null)
    val activeCard: StateFlow<QuickAnswerCardData?> = _activeCard.asStateFlow()

    private val _isOverlaySheetVisible = MutableStateFlow(false)
    val isOverlaySheetVisible: StateFlow<Boolean> = _isOverlaySheetVisible.asStateFlow()

    private val _isWakeWordServiceRunning = MutableStateFlow(false)
    val isWakeWordServiceRunning: StateFlow<Boolean> = _isWakeWordServiceRunning.asStateFlow()

    private val _isFloatingOrbRunning = MutableStateFlow(false)
    val isFloatingOrbRunning: StateFlow<Boolean> = _isFloatingOrbRunning.asStateFlow()

    private val _flashlightOn = MutableStateFlow(false)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _lastWakeWordEvent = MutableStateFlow<String?>(null)
    val lastWakeWordEvent: StateFlow<String?> = _lastWakeWordEvent.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            ConversationMessage(
                isUser = false,
                text = "Hi, I'm Janvi! Tap the glowing orb or say \"Janvi\" whenever you need me."
            )
        )
    )
    val messages: StateFlow<List<ConversationMessage>> = _messages.asStateFlow()

    /** Emits when the wake word is detected, with an optional inline command. */
    private val _wakeTriggers = MutableSharedFlow<String?>(extraBufferCapacity = 4)
    val wakeTriggers: SharedFlow<String?> = _wakeTriggers.asSharedFlow()

    /** Signals WakeWordService to pause or resume mic capture so STT never collides. */
    private val _pauseWakeWordSignal = MutableStateFlow(false)
    val pauseWakeWordSignal: StateFlow<Boolean> = _pauseWakeWordSignal.asStateFlow()

    fun setState(newState: AssistantState) {
        _state.value = newState
    }

    fun setAudioLevel(level: Float) {
        _audioLevel.value = level.coerceIn(0f, 1f)
    }

    fun setLiveTranscript(text: String) {
        _liveTranscript.value = text
    }

    fun setAssistantReply(text: String) {
        _assistantReply.value = text
    }

    fun setActiveCard(card: QuickAnswerCardData?) {
        _activeCard.value = card
    }

    fun setOverlaySheetVisible(visible: Boolean) {
        _isOverlaySheetVisible.value = visible
    }

    fun setWakeWordServiceRunning(running: Boolean) {
        _isWakeWordServiceRunning.value = running
    }

    fun setFloatingOrbRunning(running: Boolean) {
        _isFloatingOrbRunning.value = running
    }

    fun setFlashlightOn(on: Boolean) {
        _flashlightOn.value = on
    }

    fun setPauseWakeWord(paused: Boolean) {
        _pauseWakeWordSignal.value = paused
    }

    fun emitWakeTrigger(inlineCommand: String?) {
        _lastWakeWordEvent.value = inlineCommand?.takeIf { it.isNotBlank() } ?: "Janvi"
        _wakeTriggers.tryEmit(inlineCommand)
    }

    fun addMessage(message: ConversationMessage) {
        _messages.update { current -> (current + message).takeLast(50) }
    }

    fun clearHistory() {
        _messages.value = listOf(
            ConversationMessage(
                isUser = false,
                text = "Conversation cleared. Say \"Janvi\" or tap the orb whenever you need me."
            )
        )
        _activeCard.value = null
        _liveTranscript.value = ""
        _assistantReply.value = ""
    }
}
