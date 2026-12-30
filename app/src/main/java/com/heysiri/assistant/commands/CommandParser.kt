package com.heysiri.assistant.commands

import com.heysiri.assistant.data.ParsedCommand
import com.heysiri.assistant.data.SettingsPanelType
import com.heysiri.assistant.data.VolumeAction
import com.heysiri.assistant.wakeword.WakeWordMatcher
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Pure-Kotlin natural-language command parser (fully unit-testable without Android dependencies).
 * Strips any leading wake phrase (e.g., "Janvi open YouTube" -> "open YouTube") before matching.
 */
object CommandParser {

    fun parse(rawInput: String): ParsedCommand {
        val original = rawInput.trim()
        if (original.isEmpty()) return ParsedCommand.Unknown("")

        val wakeMatch = WakeWordMatcher.match(original)
        val effectiveText = if (wakeMatch.matched) {
            wakeMatch.trailingCommand ?: return ParsedCommand.Greeting
        } else {
            original
        }

        val normalized = effectiveText
            .lowercase(Locale.ROOT)
            .replace(Regex("[?.!,]+$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) return ParsedCommand.Greeting

        // 1. Stop / dismiss commands
        if (normalized in setOf("stop", "cancel", "close", "dismiss", "never mind", "nevermind", "goodbye", "bye")) {
            return ParsedCommand.StopAssistant
        }

        // 2. Flashlight
        parseFlashlight(normalized)?.let { return it }

        // 3. Alarms & Timers
        parseAlarm(normalized)?.let { return it }
        parseTimer(normalized)?.let { return it }

        // 4. Phone calls
        parseCall(effectiveText, normalized)?.let { return it }

        // 5. Volume controls
        parseVolume(normalized)?.let { return it }

        // 6. Settings panels (Wi-Fi, Bluetooth, Internet, Display, etc.)
        parseSettingsPanel(normalized)?.let { return it }

        // 7. Open apps ("Open YouTube", "Launch WhatsApp", "Start Camera")
        parseOpenApp(effectiveText, normalized)?.let { return it }

        // 8. Built-in Q&A (time, date, battery, math, identity, help, joke, greeting)
        parseBuiltInQa(normalized)?.let { return it }

        // 9. Explicit web search
        parseWebSearch(effectiveText, normalized)?.let { return it }

        // 10. Default fallback: quick web search & Q&A card
        return ParsedCommand.WebSearch(query = effectiveText, autoOpenBrowser = false)
    }

    private fun parseFlashlight(normalized: String): ParsedCommand? {
        val mentionsTorch = normalized.contains("flashlight") ||
            normalized.contains("torch") ||
            normalized.contains("flash light")
        if (!mentionsTorch) return null

        return when {
            normalized.contains("turn off") ||
                normalized.contains("switch off") ||
                normalized.contains("disable") ||
                normalized.endsWith(" off") ||
                normalized.startsWith("off ") -> ParsedCommand.SetFlashlight(false)

            normalized.contains("turn on") ||
                normalized.contains("switch on") ||
                normalized.contains("enable") ||
                normalized.endsWith(" on") ||
                normalized.startsWith("on ") -> ParsedCommand.SetFlashlight(true)

            normalized.contains("toggle") || normalized == "flashlight" || normalized == "torch" ->
                ParsedCommand.ToggleFlashlight

            else -> ParsedCommand.ToggleFlashlight
        }
    }

    private fun parseAlarm(normalized: String): ParsedCommand? {
        if (!normalized.contains("alarm")) return null

        // Pattern: "7:30 am", "7 am", "19:00", "7:15 p.m."
        val timeRegex = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?\b""")
        val forIndex = normalized.indexOf("for").takeIf { it >= 0 }
            ?: normalized.indexOf("at").takeIf { it >= 0 }
            ?: 0
        val searchSlice = normalized.substring(forIndex)
        val match = timeRegex.find(searchSlice) ?: timeRegex.find(normalized) ?: return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val meridiem = match.groupValues[3].replace(".", "").lowercase(Locale.ROOT)

        if (minute !in 0..59) return null

        when (meridiem) {
            "am" -> {
                if (hour == 12) hour = 0
                if (hour !in 0..11) return null
            }
            "pm" -> {
                if (hour in 1..11) hour += 12
                if (hour !in 12..23) return null
            }
            else -> {
                if (hour !in 0..23) return null
            }
        }

        val labelRegex = Regex("""(?:called|labeled|named|for\s+my)\s+(.+)$""")
        val label = labelRegex.find(normalized)?.groupValues?.get(1)?.trim()

        return ParsedCommand.SetAlarm(
            hour24 = hour,
            minute = minute,
            label = label?.takeIf { it.isNotEmpty() }
        )
    }

    private fun parseTimer(normalized: String): ParsedCommand? {
        if (!normalized.contains("timer") && !normalized.contains("countdown")) return null

        var totalSeconds = 0
        val unitRegex = Regex("""(\d+)\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b""")
        val matches = unitRegex.findAll(normalized).toList()
        if (matches.isEmpty()) return null

        for (match in matches) {
            val value = match.groupValues[1].toIntOrNull() ?: continue
            val unit = match.groupValues[2]
            totalSeconds += when {
                unit.startsWith("h") -> value * 3600
                unit.startsWith("m") -> value * 60
                else -> value
            }
        }

        if (totalSeconds <= 0) return null

        val labelRegex = Regex("""(?:called|labeled|named)\s+(.+)$""")
        val label = labelRegex.find(normalized)?.groupValues?.get(1)?.trim()
        return ParsedCommand.SetTimer(totalSeconds, label?.takeIf { it.isNotEmpty() })
    }

    private fun parseCall(original: String, normalized: String): ParsedCommand? {
        val prefixes = listOf("call ", "phone ", "dial ", "ring ", "make a call to ", "call up ")
        val matchedPrefix = prefixes.firstOrNull { normalized.startsWith(it) } ?: return null
        val target = original
            .drop(matchedPrefix.length)
            .trim()
            .removePrefix("my ")
            .trimEnd('.', '!', '?')
            .trim()

        if (target.isEmpty()) return null

        val digitsOnly = target.filter { it.isDigit() || it == '+' }
        val isPhoneNumber = digitsOnly.count { it.isDigit() } >= 3 &&
            target.all { it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' }

        return ParsedCommand.CallContact(
            target = if (isPhoneNumber) digitsOnly else target,
            isPhoneNumber = isPhoneNumber
        )
    }

    private fun parseVolume(normalized: String): ParsedCommand? {
        val hasVolumeWord = normalized.contains("volume") || normalized.contains("sound")
        val isDirectAudioCmd = normalized == "mute" ||
            normalized == "unmute" ||
            normalized.startsWith("mute ") ||
            normalized.startsWith("unmute ") ||
            normalized.contains("volume up") ||
            normalized.contains("volume down") ||
            normalized.contains("louder") ||
            normalized.contains("quieter") ||
            normalized.contains("softer")

        if (!hasVolumeWord && !isDirectAudioCmd) return null

        val percentRegex = Regex("""(\d{1,3})\s*(?:%|percent)?\b""")
        if (hasVolumeWord && (normalized.contains("set ") || normalized.contains("to "))) {
            val pct = percentRegex.find(normalized)?.groupValues?.get(1)?.toIntOrNull()
            if (pct != null && pct in 0..100) {
                return ParsedCommand.AdjustVolume(VolumeAction.SET_PERCENT, pct)
            }
        }

        return when {
            normalized.contains("unmute") -> ParsedCommand.AdjustVolume(VolumeAction.UNMUTE)
            normalized.contains("mute") || normalized.contains("silent") ->
                ParsedCommand.AdjustVolume(VolumeAction.MUTE)
            normalized.contains("max") || normalized.contains("full") ->
                ParsedCommand.AdjustVolume(VolumeAction.MAX)
            normalized.contains("up") ||
                normalized.contains("increase") ||
                normalized.contains("raise") ||
                normalized.contains("louder") ||
                normalized.contains("higher") -> ParsedCommand.AdjustVolume(VolumeAction.UP)
            normalized.contains("down") ||
                normalized.contains("decrease") ||
                normalized.contains("lower") ||
                normalized.contains("quieter") ||
                normalized.contains("softer") -> ParsedCommand.AdjustVolume(VolumeAction.DOWN)
            else -> null
        }
    }

    private fun parseSettingsPanel(normalized: String): ParsedCommand? {
        val isSettingsIntent = normalized.contains("wifi") ||
            normalized.contains("wi-fi") ||
            normalized.contains("wi fi") ||
            normalized.contains("bluetooth") ||
            normalized.contains("internet") ||
            normalized.contains("mobile data") ||
            normalized.contains("hotspot") ||
            normalized.contains("airplane mode") ||
            normalized.contains("flight mode") ||
            normalized.contains("brightness") ||
            normalized.contains("display settings") ||
            normalized.contains("sound settings") ||
            normalized.contains("location settings") ||
            normalized.contains("battery settings") ||
            normalized == "settings" ||
            normalized == "open settings"

        if (!isSettingsIntent) return null

        val panel = when {
            normalized.contains("wi-fi") || normalized.contains("wifi") || normalized.contains("wi fi") ->
                SettingsPanelType.WIFI
            normalized.contains("bluetooth") -> SettingsPanelType.BLUETOOTH
            normalized.contains("internet") || normalized.contains("mobile data") || normalized.contains("hotspot") ->
                SettingsPanelType.INTERNET
            normalized.contains("airplane") || normalized.contains("flight mode") ->
                SettingsPanelType.AIRPLANE_MODE
            normalized.contains("brightness") || normalized.contains("display") ->
                SettingsPanelType.DISPLAY
            normalized.contains("sound") -> SettingsPanelType.SOUND
            normalized.contains("location") -> SettingsPanelType.LOCATION
            normalized.contains("battery") -> SettingsPanelType.BATTERY
            else -> SettingsPanelType.GENERAL
        }
        return ParsedCommand.OpenSettingsPanel(panel)
    }

    private fun parseOpenApp(original: String, normalized: String): ParsedCommand? {
        val verbs = listOf("open ", "launch ", "start ", "run ")
        val prefix = verbs.firstOrNull { normalized.startsWith(it) } ?: return null
        val appName = original
            .drop(prefix.length)
            .trim()
            .removePrefix("the ")
            .removeSuffix(" app")
            .trimEnd('.', '!', '?')
            .trim()

        if (appName.isEmpty()) return null
        return ParsedCommand.OpenApp(appName)
    }

    private fun parseBuiltInQa(normalized: String): ParsedCommand? {
        when {
            normalized in setOf("hi", "hello", "hey", "good morning", "good afternoon", "good evening") ->
                return ParsedCommand.Greeting

            normalized.contains("what time") ||
                normalized.contains("current time") ||
                normalized == "time" ||
                normalized.contains("tell me the time") ->
                return ParsedCommand.TellTime

            normalized.contains("what date") ||
                normalized.contains("what day") ||
                normalized.contains("today's date") ||
                normalized.contains("todays date") ||
                normalized == "date" ->
                return ParsedCommand.TellDate

            normalized.contains("battery") ->
                return ParsedCommand.CheckBattery

            normalized.contains("who are you") ||
                normalized.contains("what is your name") ||
                normalized.contains("what's your name") ->
                return ParsedCommand.Identity

            normalized.contains("what can you do") ||
                normalized == "help" ||
                normalized.contains("commands") ->
                return ParsedCommand.Help

            normalized.contains("tell me a joke") ||
                normalized == "joke" ||
                normalized.contains("make me laugh") ->
                return ParsedCommand.Joke
        }

        evaluateSimpleMath(normalized)?.let { return it }
        return null
    }

    private fun evaluateSimpleMath(normalized: String): ParsedCommand.MathQuery? {
        val cleaned = normalized
            .removePrefix("what is ")
            .removePrefix("what's ")
            .removePrefix("calculate ")
            .removePrefix("compute ")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("x", "*")
            .replace("divided by", "/")
            .replace("over", "/")
            .replace("plus", "+")
            .replace("minus", "-")
            .trim()

        val regex = Regex("""^(-?\d+(?:\.\d+)?)\s*([+\-*/])\s*(-?\d+(?:\.\d+)?)$""")
        val match = regex.matchEntire(cleaned) ?: return null
        val left = match.groupValues[1].toBigDecimalOrNull() ?: return null
        val op = match.groupValues[2]
        val right = match.groupValues[3].toBigDecimalOrNull() ?: return null

        val result = when (op) {
            "+" -> left.add(right)
            "-" -> left.subtract(right)
            "*" -> left.multiply(right)
            "/" -> {
                if (right.compareTo(BigDecimal.ZERO) == 0) return null
                left.divide(right, 4, RoundingMode.HALF_UP)
            }
            else -> return null
        }.stripTrailingZeros()

        return ParsedCommand.MathQuery(
            expression = "${left.stripTrailingZeros().toPlainString()} $op ${right.stripTrailingZeros().toPlainString()}",
            resultFormatted = result.toPlainString()
        )
    }

    private fun parseWebSearch(original: String, normalized: String): ParsedCommand? {
        val prefixes = listOf(
            "search google for ",
            "search the web for ",
            "search for ",
            "google ",
            "look up ",
            "search "
        )
        val prefix = prefixes.firstOrNull { normalized.startsWith(it) } ?: return null
        val query = original.drop(prefix.length).trim().trimEnd('?', '.', '!')
        if (query.isEmpty()) return null
        return ParsedCommand.WebSearch(query = query, autoOpenBrowser = true)
    }
}
