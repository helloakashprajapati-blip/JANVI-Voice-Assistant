package com.heysiri.assistant.service

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.heysiri.assistant.MainActivity
import com.heysiri.assistant.data.AssistantRepository
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.wakeword.SpeechWakeWordDetector
import com.heysiri.assistant.wakeword.WakeWordDetector
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground Service with `foregroundServiceType="microphone"` that keeps listening for
 * the wake phrase "Janvi" in the background.
 *
 * Automatically pauses mic capture whenever [AssistantRepository.pauseWakeWordSignal] is true
 * (e.g., while foreground command STT or TTS is running) to prevent recognizer contention and echo.
 */
class WakeWordService : LifecycleService() {

    private var detector: WakeWordDetector? = null
    private var notificationManager: NotificationManager? = null

    override fun onCreate() {
        super.onCreate()
        ServiceNotificationHelper.createChannels(this)
        notificationManager = getSystemService(NotificationManager::class.java)

        // Swap SpeechWakeWordDetector with a Vosk or Porcupine implementation here if desired.
        detector = SpeechWakeWordDetector(this).apply {
            onWakeWordDetected = { trailingCommand ->
                handleWakeWordTriggered(trailingCommand)
            }
            onAudioLevelChanged = { level ->
                if (AssistantRepository.state.value == AssistantState.WAKE_LISTENING) {
                    AssistantRepository.setAudioLevel(level * 0.6f)
                }
            }
            onStatusChanged = { isListening, statusMessage ->
                if (isListening && !AssistantRepository.pauseWakeWordSignal.value) {
                    if (AssistantRepository.state.value == AssistantState.IDLE) {
                        AssistantRepository.setState(AssistantState.WAKE_LISTENING)
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    val notification = ServiceNotificationHelper.buildWakeWordNotification(
                        this@WakeWordService,
                        statusMessage
                    )
                    notificationManager?.notify(
                        ServiceNotificationHelper.NOTIFICATION_ID_WAKE_WORD,
                        notification
                    )
                }
            }
        }

        lifecycleScope.launch {
            AssistantRepository.pauseWakeWordSignal.collectLatest { paused ->
                if (paused) {
                    detector?.pause()
                } else if (AssistantRepository.isWakeWordServiceRunning.value) {
                    detector?.resume()
                    if (AssistantRepository.state.value == AssistantState.IDLE) {
                        AssistantRepository.setState(AssistantState.WAKE_LISTENING)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        if (intent?.action == ACTION_STOP) {
            stopWakeWordService()
            return START_NOT_STICKY
        }

        if (!hasRecordAudioPermission(this)) {
            Log.w(TAG, "Cannot start WakeWordService without RECORD_AUDIO permission")
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = ServiceNotificationHelper.buildWakeWordNotification(this)
        val started = runCatching {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                ServiceNotificationHelper.NOTIFICATION_ID_WAKE_WORD,
                notification,
                type
            )
            true
        }.getOrElse { e ->
            Log.e(TAG, "Failed to enter foreground microphone mode", e)
            false
        }

        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        AssistantRepository.setWakeWordServiceRunning(true)
        AssistantRepository.setState(AssistantState.WAKE_LISTENING)
        detector?.start()

        return START_STICKY
    }

    private fun handleWakeWordTriggered(trailingCommand: String?) {
        AssistantRepository.setPauseWakeWord(true)
        AssistantRepository.emitWakeTrigger(trailingCommand)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(MainActivity.EXTRA_TRIGGER_LISTENING, true)
            if (!trailingCommand.isNullOrBlank()) {
                putExtra(MainActivity.EXTRA_INLINE_COMMAND, trailingCommand)
            }
        }
        runCatching { startActivity(launchIntent) }
    }

    private fun stopWakeWordService() {
        detector?.stop()
        AssistantRepository.setWakeWordServiceRunning(false)
        AssistantRepository.setAudioLevel(0f)
        if (AssistantRepository.state.value == AssistantState.WAKE_LISTENING) {
            AssistantRepository.setState(AssistantState.IDLE)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        detector?.release()
        detector = null
        AssistantRepository.setWakeWordServiceRunning(false)
        if (AssistantRepository.state.value == AssistantState.WAKE_LISTENING) {
            AssistantRepository.setState(AssistantState.IDLE)
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "WakeWordService"
        const val ACTION_START = "com.heysiri.assistant.action.START_WAKE_WORD"
        const val ACTION_STOP = "com.heysiri.assistant.action.STOP_WAKE_WORD"

        fun hasRecordAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context) {
            if (!hasRecordAudioPermission(context)) return
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
