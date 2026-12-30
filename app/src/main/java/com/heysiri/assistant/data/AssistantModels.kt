package com.heysiri.assistant.data

import java.util.UUID

/**
 * Current visual and behavioral phase of the voice assistant.
 */
enum class AssistantState {
    /** Resting state; user can tap the orb or say "Janvi". */
    IDLE,

    /** Background wake-word detector is actively monitoring for "Janvi". */
    WAKE_LISTENING,

    /** Active command listening (bottom Siri overlay visible, mic streaming). */
    LISTENING,

    /** Parsing and executing a recognized command. */
    PROCESSING,

    /** Assistant is speaking a reply via TextToSpeech. */
    SPEAKING,

    /** Transient error state (e.g., mic unavailable or no speech heard). */
    ERROR
}

enum class AnswerCardType {
    APP_LAUNCH,
    PHONE_CALL,
    FLASHLIGHT,
    SETTINGS_PANEL,
    VOLUME,
    ALARM,
    TIMER,
    WEB_SEARCH,
    QUICK_ANSWER,
    BATTERY,
    TIME_DATE,
    ERROR
}

/**
 * Rich card displayed inside the Siri bottom overlay alongside the assistant's reply.
 */
data class QuickAnswerCardData(
    val type: AnswerCardType,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val actionLabel: String? = null,
    val actionUrl: String? = null,
    val isEnabled: Boolean? = null
)

/**
 * A single message in the conversation history.
 */
data class ConversationMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val card: QuickAnswerCardData? = null
)

/**
 * Strongly typed command intents produced by [com.heysiri.assistant.commands.CommandParser].
 */
sealed interface ParsedCommand {
    data class OpenApp(val appName: String) : ParsedCommand
    data class CallContact(val target: String, val isPhoneNumber: Boolean) : ParsedCommand
    data class SetFlashlight(val enabled: Boolean) : ParsedCommand
    data object ToggleFlashlight : ParsedCommand
    data class OpenSettingsPanel(val panel: SettingsPanelType) : ParsedCommand
    data class AdjustVolume(val action: VolumeAction, val targetPercent: Int? = null) : ParsedCommand
    data class SetAlarm(val hour24: Int, val minute: Int, val label: String?) : ParsedCommand
    data class SetTimer(val durationSeconds: Int, val label: String?) : ParsedCommand
    data class WebSearch(val query: String, val autoOpenBrowser: Boolean = false) : ParsedCommand
    data object TellTime : ParsedCommand
    data object TellDate : ParsedCommand
    data object CheckBattery : ParsedCommand
    data class MathQuery(val expression: String, val resultFormatted: String) : ParsedCommand
    data object Greeting : ParsedCommand
    data object Identity : ParsedCommand
    data object Help : ParsedCommand
    data object Joke : ParsedCommand
    data object StopAssistant : ParsedCommand
    data class Unknown(val rawText: String) : ParsedCommand
}

enum class SettingsPanelType(val displayName: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    INTERNET("Internet & Connectivity"),
    AIRPLANE_MODE("Airplane Mode"),
    DISPLAY("Display & Brightness"),
    SOUND("Sound & Vibration"),
    LOCATION("Location"),
    BATTERY("Battery"),
    GENERAL("Settings")
}

enum class VolumeAction {
    UP,
    DOWN,
    MUTE,
    UNMUTE,
    MAX,
    SET_PERCENT
}

/**
 * Result returned by [com.heysiri.assistant.commands.CommandActionHandler].
 */
data class ActionResult(
    val spokenReply: String,
    val displayText: String = spokenReply,
    val card: QuickAnswerCardData? = null,
    val shouldDismissOverlay: Boolean = false,
    val isError: Boolean = false
)

/**
 * Snapshot of all permissions relevant to the assistant.
 */
data class PermissionStatus(
    val recordAudio: Boolean = false,
    val callPhone: Boolean = false,
    val readContacts: Boolean = false,
    val camera: Boolean = false,
    val postNotifications: Boolean = false,
    val overlayWindow: Boolean = false
) {
    val canListen: Boolean get() = recordAudio
    val allCoreGranted: Boolean get() = recordAudio && camera && callPhone
}
