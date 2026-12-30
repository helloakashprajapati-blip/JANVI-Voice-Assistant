package com.heysiri.assistant.commands

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import androidx.core.content.ContextCompat
import com.heysiri.assistant.data.ActionResult
import com.heysiri.assistant.data.AnswerCardType
import com.heysiri.assistant.data.ParsedCommand
import com.heysiri.assistant.data.QuickAnswerCardData
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Executes a [ParsedCommand] and produces a spoken reply plus an optional rich [QuickAnswerCardData].
 */
class CommandActionHandler(
    private val context: Context
) {
    private val appLauncher = AppLauncher(context)
    private val contactsHelper = ContactsHelper(context)
    private val deviceController = DeviceController(context)

    private val jokes = listOf(
        "Why did the smartphone need glasses? Because it lost all its contacts.",
        "Why do programmers prefer dark mode? Because light attracts bugs.",
        "I told my Wi-Fi router a joke. It didn't get it at first, then the connection dropped.",
        "What did one Android say to the other? Keep calm and clear your cache."
    )

    fun execute(command: ParsedCommand): ActionResult = when (command) {
        is ParsedCommand.OpenApp -> handleOpenApp(command)
        is ParsedCommand.CallContact -> handleCall(command)
        is ParsedCommand.SetFlashlight -> handleFlashlight(command.enabled)
        is ParsedCommand.ToggleFlashlight -> handleToggleFlashlight()
        is ParsedCommand.OpenSettingsPanel -> handleSettingsPanel(command)
        is ParsedCommand.AdjustVolume -> handleVolume(command)
        is ParsedCommand.SetAlarm -> handleSetAlarm(command)
        is ParsedCommand.SetTimer -> handleSetTimer(command)
        is ParsedCommand.WebSearch -> handleWebSearch(command)
        ParsedCommand.TellTime -> handleTellTime()
        ParsedCommand.TellDate -> handleTellDate()
        ParsedCommand.CheckBattery -> handleCheckBattery()
        is ParsedCommand.MathQuery -> handleMath(command)
        ParsedCommand.Greeting -> ActionResult(
            spokenReply = "Hey! How can I help you?",
            card = QuickAnswerCardData(
                type = AnswerCardType.QUICK_ANSWER,
                title = "Ready to help",
                subtitle = "Try \"Open YouTube\", \"Flashlight on\", or \"Set an alarm for 7 AM\""
            )
        )
        ParsedCommand.Identity -> ActionResult(
            spokenReply = "I'm Janvi, your Android voice assistant. I can open apps, make calls, control settings, set alarms, and search the web.",
            card = QuickAnswerCardData(
                type = AnswerCardType.QUICK_ANSWER,
                title = "JANVI Assistant",
                subtitle = "Your personal Kotlin & Jetpack Compose voice assistant"
            )
        )
        ParsedCommand.Help -> ActionResult(
            spokenReply = "You can ask me to open apps, call someone, turn on the flashlight, change volume, open Wi-Fi or Bluetooth, set alarms or timers, or search Google.",
            card = QuickAnswerCardData(
                type = AnswerCardType.QUICK_ANSWER,
                title = "Things you can say",
                subtitle = "• \"Open YouTube\"\n• \"Call Mom\"\n• \"Turn on flashlight\"\n• \"Set an alarm for 7 AM\"\n• \"Search weather today\""
            )
        )
        ParsedCommand.Joke -> {
            val joke = jokes[Random.nextInt(jokes.size)]
            ActionResult(
                spokenReply = joke,
                card = QuickAnswerCardData(
                    type = AnswerCardType.QUICK_ANSWER,
                    title = "Quick Joke",
                    subtitle = joke
                )
            )
        }
        ParsedCommand.StopAssistant -> ActionResult(
            spokenReply = "Okay, let me know if you need anything else.",
            shouldDismissOverlay = true
        )
        is ParsedCommand.Unknown -> ActionResult(
            spokenReply = "I didn't catch a command. Try asking me to open an app or search the web.",
            isError = true
        )
    }

    private fun handleOpenApp(command: ParsedCommand.OpenApp): ActionResult {
        val outcome = appLauncher.openApp(command.appName)
        return ActionResult(
            spokenReply = outcome.message,
            card = QuickAnswerCardData(
                type = if (outcome.success) AnswerCardType.APP_LAUNCH else AnswerCardType.ERROR,
                title = outcome.resolvedName,
                subtitle = if (outcome.success) "App launched" else "Not found on this device",
                badge = if (outcome.success) "LAUNCHED" else "NOT FOUND"
            ),
            isError = !outcome.success
        )
    }

    private fun handleCall(command: ParsedCommand.CallContact): ActionResult {
        val resolvedName: String
        val dialNumber: String

        if (command.isPhoneNumber) {
            resolvedName = command.target
            dialNumber = command.target
        } else {
            val contact = contactsHelper.findContactByName(command.target)
            if (contact != null) {
                resolvedName = contact.displayName
                dialNumber = contact.phoneNumber
            } else {
                val hint = if (contactsHelper.hasContactsPermission()) {
                    "I couldn't find ${command.target} in your contacts."
                } else {
                    "Allow Contacts permission to look up ${command.target}, or say a phone number."
                }
                return ActionResult(
                    spokenReply = hint,
                    card = QuickAnswerCardData(
                        type = AnswerCardType.PHONE_CALL,
                        title = "Call ${command.target}",
                        subtitle = hint,
                        badge = if (contactsHelper.hasContactsPermission()) "NOT FOUND" else "PERMISSION"
                    ),
                    isError = true
                )
            }
        }

        val canCallDirectly = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = Intent(
            if (canCallDirectly) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            Uri.parse("tel:${Uri.encode(dialNumber)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            val reply = if (canCallDirectly) {
                "Calling $resolvedName."
            } else {
                "Opening dialer for $resolvedName."
            }
            ActionResult(
                spokenReply = reply,
                card = QuickAnswerCardData(
                    type = AnswerCardType.PHONE_CALL,
                    title = resolvedName,
                    subtitle = dialNumber,
                    badge = if (canCallDirectly) "CALLING" else "DIALER"
                )
            )
        }.getOrElse {
            ActionResult(
                spokenReply = "Couldn't start a phone call on this device.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.ERROR,
                    title = "Call failed",
                    subtitle = "No phone app available"
                ),
                isError = true
            )
        }
    }

    private fun handleFlashlight(enabled: Boolean): ActionResult {
        val result = deviceController.setFlashlight(enabled)
        return ActionResult(
            spokenReply = result.message,
            card = QuickAnswerCardData(
                type = AnswerCardType.FLASHLIGHT,
                title = "Flashlight",
                subtitle = if (enabled) "Torch turned ON" else "Torch turned OFF",
                badge = if (enabled) "ON" else "OFF",
                isEnabled = result.stateFlag
            ),
            isError = !result.success
        )
    }

    private fun handleToggleFlashlight(): ActionResult {
        val result = deviceController.toggleFlashlight()
        val isOn = result.stateFlag == true
        return ActionResult(
            spokenReply = result.message,
            card = QuickAnswerCardData(
                type = AnswerCardType.FLASHLIGHT,
                title = "Flashlight",
                subtitle = if (isOn) "Torch turned ON" else "Torch turned OFF",
                badge = if (isOn) "ON" else "OFF",
                isEnabled = result.stateFlag
            ),
            isError = !result.success
        )
    }

    private fun handleSettingsPanel(command: ParsedCommand.OpenSettingsPanel): ActionResult {
        val result = deviceController.openSettingsPanel(command.panel)
        return ActionResult(
            spokenReply = result.message,
            card = QuickAnswerCardData(
                type = AnswerCardType.SETTINGS_PANEL,
                title = command.panel.displayName,
                subtitle = "Opened quick settings panel",
                badge = "SETTINGS"
            ),
            isError = !result.success
        )
    }

    private fun handleVolume(command: ParsedCommand.AdjustVolume): ActionResult {
        val result = deviceController.adjustVolume(command.action, command.targetPercent)
        return ActionResult(
            spokenReply = result.message,
            card = QuickAnswerCardData(
                type = AnswerCardType.VOLUME,
                title = "Media Volume",
                subtitle = result.message,
                badge = command.action.name.replace("_", " ")
            ),
            isError = !result.success
        )
    }

    private fun handleSetAlarm(command: ParsedCommand.SetAlarm): ActionResult {
        val displayTime = format12Hour(command.hour24, command.minute)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, command.hour24)
            putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
            command.label?.let { putExtra(AlarmClock.EXTRA_MESSAGE, it) }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            val labelSuffix = command.label?.let { " labeled $it" }.orEmpty()
            ActionResult(
                spokenReply = "Setting an alarm for $displayTime$labelSuffix.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.ALARM,
                    title = displayTime,
                    subtitle = command.label ?: "Alarm requested in Clock app",
                    badge = "ALARM"
                )
            )
        }.getOrElse {
            ActionResult(
                spokenReply = "I couldn't find a Clock app to set that alarm.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.ERROR,
                    title = "Alarm unavailable",
                    subtitle = "No clock handler found"
                ),
                isError = true
            )
        }
    }

    private fun handleSetTimer(command: ParsedCommand.SetTimer): ActionResult {
        val humanDuration = formatDuration(command.durationSeconds)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, command.durationSeconds)
            command.label?.let { putExtra(AlarmClock.EXTRA_MESSAGE, it) }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            ActionResult(
                spokenReply = "Starting a timer for $humanDuration.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.TIMER,
                    title = humanDuration,
                    subtitle = command.label ?: "Timer started in Clock app",
                    badge = "TIMER"
                )
            )
        }.getOrElse {
            ActionResult(
                spokenReply = "I couldn't find a Clock app to start that timer.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.ERROR,
                    title = "Timer unavailable",
                    subtitle = "No clock handler found"
                ),
                isError = true
            )
        }
    }

    private fun handleWebSearch(command: ParsedCommand.WebSearch): ActionResult {
        val encoded = URLEncoder.encode(command.query, "UTF-8")
        val url = "https://www.google.com/search?q=$encoded"

        if (command.autoOpenBrowser) {
            openUrl(url)
        }

        val reply = if (command.autoOpenBrowser) {
            "Here's what I found on Google for ${command.query}."
        } else {
            "I found web results for \"${command.query}\". Tap Search on Google to open them."
        }

        return ActionResult(
            spokenReply = reply,
            card = QuickAnswerCardData(
                type = AnswerCardType.WEB_SEARCH,
                title = command.query,
                subtitle = "Google Search • Tap to explore live results",
                badge = "WEB",
                actionLabel = "Search on Google",
                actionUrl = url
            )
        )
    }

    private fun handleTellTime(): ActionResult {
        val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        return ActionResult(
            spokenReply = "It's $now.",
            card = QuickAnswerCardData(
                type = AnswerCardType.TIME_DATE,
                title = now,
                subtitle = "Current local time",
                badge = "TIME"
            )
        )
    }

    private fun handleTellDate(): ActionResult {
        val today = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
        return ActionResult(
            spokenReply = "Today is $today.",
            card = QuickAnswerCardData(
                type = AnswerCardType.TIME_DATE,
                title = today,
                subtitle = "Today's date",
                badge = "DATE"
            )
        )
    }

    private fun handleCheckBattery(): ActionResult {
        val info = deviceController.readBatteryInfo()
        return if (info.percent >= 0) {
            val status = if (info.isCharging) "and charging" else "and not charging"
            ActionResult(
                spokenReply = "Your battery is at ${info.percent} percent $status.",
                card = QuickAnswerCardData(
                    type = AnswerCardType.BATTERY,
                    title = "${info.percent}% Battery",
                    subtitle = if (info.isCharging) "Charging now" else "Running on battery",
                    badge = if (info.isCharging) "CHARGING" else "BATTERY",
                    isEnabled = info.isCharging
                )
            )
        } else {
            ActionResult(
                spokenReply = "I couldn't read the battery level right now.",
                isError = true
            )
        }
    }

    private fun handleMath(command: ParsedCommand.MathQuery): ActionResult = ActionResult(
        spokenReply = "${command.expression} equals ${command.resultFormatted}.",
        card = QuickAnswerCardData(
            type = AnswerCardType.QUICK_ANSWER,
            title = "= ${command.resultFormatted}",
            subtitle = command.expression,
            badge = "CALC"
        )
    )

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun format12Hour(hour24: Int, minute: Int): String {
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return if (minute == 0) {
            "$hour12:00 $suffix"
        } else {
            String.format(Locale.US, "%d:%02d %s", hour12, minute, suffix)
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val parts = mutableListOf<String>()
        if (hours > 0) parts += "$hours ${if (hours == 1) "hour" else "hours"}"
        if (minutes > 0) parts += "$minutes ${if (minutes == 1) "minute" else "minutes"}"
        if (seconds > 0) parts += "$seconds ${if (seconds == 1) "second" else "seconds"}"
        return parts.joinToString(" ").ifEmpty { "0 seconds" }
    }
}
