package com.heysiri.assistant.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.heysiri.assistant.commands.CommandActionHandler
import com.heysiri.assistant.commands.CommandParser
import com.heysiri.assistant.data.AssistantRepository
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.data.ConversationMessage
import com.heysiri.assistant.data.PermissionStatus
import com.heysiri.assistant.service.FloatingOverlayService
import com.heysiri.assistant.service.WakeWordService
import com.heysiri.assistant.voice.SpeechToTextManager
import com.heysiri.assistant.voice.TextToSpeechManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * Orchestrates STT capture, command parsing, action execution, TTS voice replies,
 * speaking-wave animation, and foreground/overlay service toggles.
 */
class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val actionHandler = CommandActionHandler(appContext)
    private val sttManager = SpeechToTextManager(appContext)
    private var speakingPulseJob: Job? = null

    private val ttsManager = TextToSpeechManager(
        context = appContext,
        onSpeakingStarted = {
            AssistantRepository.setState(AssistantState.SPEAKING)
            startSpeakingPulse()
        },
        onSpeakingFinished = {
            stopSpeakingPulse()
            val nextState = if (AssistantRepository.isWakeWordServiceRunning.value) {
                AssistantState.WAKE_LISTENING
            } else {
                AssistantState.IDLE
            }
            if (AssistantRepository.state.value == AssistantState.SPEAKING) {
                AssistantRepository.setState(nextState)
            }
            if (!AssistantRepository.isOverlaySheetVisible.value) {
                AssistantRepository.setPauseWakeWord(false)
            }
        }
    )

    private val _permissions = MutableStateFlow(readPermissionStatus())
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    val state = AssistantRepository.state
    val audioLevel = AssistantRepository.audioLevel
    val liveTranscript = AssistantRepository.liveTranscript
    val assistantReply = AssistantRepository.assistantReply
    val activeCard = AssistantRepository.activeCard
    val isOverlaySheetVisible = AssistantRepository.isOverlaySheetVisible
    val isWakeWordServiceRunning = AssistantRepository.isWakeWordServiceRunning
    val isFloatingOrbRunning = AssistantRepository.isFloatingOrbRunning
    val messages = AssistantRepository.messages

    fun refreshPermissions() {
        _permissions.value = readPermissionStatus()
    }

    fun onOrbClicked() {
        refreshPermissions()
        when (AssistantRepository.state.value) {
            AssistantState.LISTENING -> sttManager.stopListening()
            AssistantState.SPEAKING -> {
                ttsManager.stop()
                startListeningSession()
            }
            AssistantState.PROCESSING -> Unit
            else -> startListeningSession()
        }
    }

    fun handleWakeTrigger(inlineCommand: String?) {
        if (!inlineCommand.isNullOrBlank()) {
            AssistantRepository.setOverlaySheetVisible(true)
            processCommandText(inlineCommand)
        } else {
            startListeningSession()
        }
    }

    fun startListeningSession() {
        refreshPermissions()
        if (!_permissions.value.recordAudio) {
            AssistantRepository.setOverlaySheetVisible(true)
            AssistantRepository.setState(AssistantState.ERROR)
            AssistantRepository.setLiveTranscript("")
            AssistantRepository.setAssistantReply(
                "Please grant Microphone permission so I can hear your commands."
            )
            return
        }

        // Pause background wake-word loop so two recognizers never fight for the mic.
        AssistantRepository.setPauseWakeWord(true)
        ttsManager.stop()
        AssistantRepository.setOverlaySheetVisible(true)
        AssistantRepository.setLiveTranscript("")
        AssistantRepository.setAssistantReply("")
        AssistantRepository.setActiveCard(null)
        AssistantRepository.setState(AssistantState.LISTENING)

        sttManager.startListening(object : SpeechToTextManager.Callbacks {
            override fun onReady() {
                AssistantRepository.setState(AssistantState.LISTENING)
            }

            override fun onPartialResult(text: String) {
                AssistantRepository.setLiveTranscript(text)
            }

            override fun onFinalResult(text: String) {
                AssistantRepository.setLiveTranscript(text)
                processCommandText(text)
            }

            override fun onRmsChanged(normalizedLevel: Float) {
                AssistantRepository.setAudioLevel(normalizedLevel)
            }

            override fun onError(message: String, errorCode: Int) {
                AssistantRepository.setState(AssistantState.ERROR)
                AssistantRepository.setAudioLevel(0f)
                AssistantRepository.setAssistantReply(message)
                AssistantRepository.setPauseWakeWord(AssistantRepository.isOverlaySheetVisible.value)
            }
        })
    }

    fun submitTypedCommand(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        AssistantRepository.setPauseWakeWord(true)
        ttsManager.stop()
        AssistantRepository.setOverlaySheetVisible(true)
        AssistantRepository.setLiveTranscript(cleaned)
        processCommandText(cleaned)
    }

    private fun processCommandText(text: String) {
        AssistantRepository.setState(AssistantState.PROCESSING)
        AssistantRepository.setAudioLevel(0f)
        AssistantRepository.addMessage(ConversationMessage(isUser = true, text = text))

        val parsed = CommandParser.parse(text)
        val result = actionHandler.execute(parsed)

        AssistantRepository.setAssistantReply(result.displayText)
        AssistantRepository.setActiveCard(result.card)
        AssistantRepository.addMessage(
            ConversationMessage(
                isUser = false,
                text = result.displayText,
                card = result.card
            )
        )

        ttsManager.speak(result.spokenReply) {
            if (result.shouldDismissOverlay) {
                dismissOverlay()
            } else if (!AssistantRepository.isOverlaySheetVisible.value) {
                AssistantRepository.setPauseWakeWord(false)
            }
        }
    }

    fun dismissOverlay() {
        sttManager.cancel()
        ttsManager.stop()
        stopSpeakingPulse()
        AssistantRepository.setOverlaySheetVisible(false)
        AssistantRepository.setAudioLevel(0f)
        AssistantRepository.setPauseWakeWord(false)
        val restingState = if (AssistantRepository.isWakeWordServiceRunning.value) {
            AssistantState.WAKE_LISTENING
        } else {
            AssistantState.IDLE
        }
        AssistantRepository.setState(restingState)
    }

    fun toggleWakeWordService(enable: Boolean): Boolean {
        refreshPermissions()
        if (enable) {
            if (!_permissions.value.recordAudio) return false
            WakeWordService.start(appContext)
            return true
        } else {
            WakeWordService.stop(appContext)
            return true
        }
    }

    fun toggleFloatingOrbService(enable: Boolean): Boolean {
        refreshPermissions()
        if (enable) {
            if (!_permissions.value.overlayWindow) return false
            FloatingOverlayService.start(appContext)
            return true
        } else {
            FloatingOverlayService.stop(appContext)
            return true
        }
    }

    fun openWebUrl(url: String) {
        actionHandler.openUrl(url)
    }

    fun clearHistory() {
        AssistantRepository.clearHistory()
    }

    private fun startSpeakingPulse() {
        speakingPulseJob?.cancel()
        speakingPulseJob = viewModelScope.launch {
            var tick = 0f
            while (true) {
                val wave = (0.35f + abs(sin(tick * 1.9f)) * 0.4f + abs(sin(tick * 0.8f)) * 0.2f)
                    .coerceIn(0.2f, 1f)
                AssistantRepository.setAudioLevel(wave)
                tick += 0.22f
                delay(50L)
            }
        }
    }

    private fun stopSpeakingPulse() {
        speakingPulseJob?.cancel()
        speakingPulseJob = null
        AssistantRepository.setAudioLevel(0f)
    }

    private fun readPermissionStatus(): PermissionStatus {
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(appContext, permission) ==
                PackageManager.PERMISSION_GRANTED

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        return PermissionStatus(
            recordAudio = granted(Manifest.permission.RECORD_AUDIO),
            callPhone = granted(Manifest.permission.CALL_PHONE),
            readContacts = granted(Manifest.permission.READ_CONTACTS),
            camera = granted(Manifest.permission.CAMERA),
            postNotifications = notificationsGranted,
            overlayWindow = Settings.canDrawOverlays(appContext)
        )
    }

    override fun onCleared() {
        stopSpeakingPulse()
        sttManager.release()
        ttsManager.release()
        super.onCleared()
    }
}
