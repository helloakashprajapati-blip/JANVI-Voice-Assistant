package com.heysiri.assistant.commands

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import com.heysiri.assistant.data.AssistantRepository
import com.heysiri.assistant.data.SettingsPanelType
import com.heysiri.assistant.data.VolumeAction
import kotlin.math.roundToInt

/**
 * Controls device hardware and system settings panels: flashlight, volume, Wi-Fi/Bluetooth
 * panels, and battery status.
 */
class DeviceController(private val context: Context) {

    data class ControlResult(
        val success: Boolean,
        val message: String,
        val stateFlag: Boolean? = null
    )

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun setFlashlight(enabled: Boolean): ControlResult {
        val manager = cameraManager
            ?: return ControlResult(false, "Camera service is not available on this device.")

        val torchCameraId = runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()

        if (torchCameraId == null) {
            return ControlResult(false, "No flashlight was found on this device.")
        }

        return runCatching {
            manager.setTorchMode(torchCameraId, enabled)
            AssistantRepository.setFlashlightOn(enabled)
            ControlResult(
                success = true,
                message = if (enabled) "Flashlight is now on." else "Flashlight is now off.",
                stateFlag = enabled
            )
        }.getOrElse { error ->
            ControlResult(false, "Couldn't toggle flashlight: ${error.localizedMessage ?: "error"}")
        }
    }

    fun toggleFlashlight(): ControlResult =
        setFlashlight(!AssistantRepository.flashlightOn.value)

    fun adjustVolume(action: VolumeAction, targetPercent: Int? = null): ControlResult {
        val audio = audioManager
            ?: return ControlResult(false, "Audio service is unavailable.")

        val stream = AudioManager.STREAM_MUSIC
        val maxVolume = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val currentVolume = audio.getStreamVolume(stream)

        return runCatching {
            when (action) {
                VolumeAction.UP -> {
                    audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    val newPct = (audio.getStreamVolume(stream) * 100f / maxVolume).roundToInt()
                    ControlResult(true, "Turned media volume up to $newPct percent.")
                }

                VolumeAction.DOWN -> {
                    audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    val newPct = (audio.getStreamVolume(stream) * 100f / maxVolume).roundToInt()
                    ControlResult(true, "Turned media volume down to $newPct percent.")
                }

                VolumeAction.MUTE -> {
                    audio.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    ControlResult(true, "Media volume is muted.", stateFlag = false)
                }

                VolumeAction.UNMUTE -> {
                    audio.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    val newPct = (audio.getStreamVolume(stream) * 100f / maxVolume).roundToInt()
                    ControlResult(true, "Media volume is unmuted at $newPct percent.", stateFlag = true)
                }

                VolumeAction.MAX -> {
                    audio.setStreamVolume(stream, maxVolume, AudioManager.FLAG_SHOW_UI)
                    ControlResult(true, "Media volume set to maximum.")
                }

                VolumeAction.SET_PERCENT -> {
                    val pct = (targetPercent ?: 50).coerceIn(0, 100)
                    val targetIndex = ((pct / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
                    audio.setStreamVolume(stream, targetIndex, AudioManager.FLAG_SHOW_UI)
                    ControlResult(true, "Set media volume to $pct percent.")
                }
            }
        }.getOrElse {
            val pct = (currentVolume * 100f / maxVolume).roundToInt()
            ControlResult(false, "Couldn't change volume (currently $pct%).")
        }
    }

    fun openSettingsPanel(panel: SettingsPanelType): ControlResult {
        val intent = when (panel) {
            SettingsPanelType.WIFI -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_WIFI)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            SettingsPanelType.INTERNET -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIRELESS_SETTINGS)
                }
            }
            SettingsPanelType.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SettingsPanelType.AIRPLANE_MODE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            SettingsPanelType.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SettingsPanelType.SOUND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            SettingsPanelType.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            SettingsPanelType.BATTERY -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            SettingsPanelType.GENERAL -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            ControlResult(true, "Opening ${panel.displayName} settings.")
        }.getOrElse {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
            ControlResult(false, "Couldn't open ${panel.displayName} directly, opened Settings instead.")
        }
    }

    data class BatteryInfo(
        val percent: Int,
        val isCharging: Boolean
    )

    fun readBatteryInfo(): BatteryInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryInfo(pct, charging)
    }
}
