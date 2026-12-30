package com.heysiri.assistant

import com.heysiri.assistant.commands.CommandParser
import com.heysiri.assistant.data.ParsedCommand
import com.heysiri.assistant.data.SettingsPanelType
import com.heysiri.assistant.data.VolumeAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesOpenAppCommands() {
        assertEquals(ParsedCommand.OpenApp("YouTube"), CommandParser.parse("Open YouTube"))
        assertEquals(ParsedCommand.OpenApp("WhatsApp"), CommandParser.parse("Janvi, launch WhatsApp"))
        assertEquals(ParsedCommand.OpenApp("Camera"), CommandParser.parse("open the Camera app"))
    }

    @Test
    fun parsesCallCommands() {
        val contactCall = CommandParser.parse("Call Mom")
        assertEquals(ParsedCommand.CallContact("Mom", isPhoneNumber = false), contactCall)

        val numberCall = CommandParser.parse("Call +91 98765 43210")
        assertEquals(ParsedCommand.CallContact("+919876543210", isPhoneNumber = true), numberCall)
    }

    @Test
    fun parsesFlashlightCommands() {
        assertEquals(ParsedCommand.SetFlashlight(true), CommandParser.parse("Turn on flashlight"))
        assertEquals(ParsedCommand.SetFlashlight(false), CommandParser.parse("Switch off the torch"))
        assertEquals(ParsedCommand.ToggleFlashlight, CommandParser.parse("Toggle flashlight"))
    }

    @Test
    fun parsesSettingsPanels() {
        assertEquals(
            ParsedCommand.OpenSettingsPanel(SettingsPanelType.WIFI),
            CommandParser.parse("Open Wi-Fi settings")
        )
        assertEquals(
            ParsedCommand.OpenSettingsPanel(SettingsPanelType.BLUETOOTH),
            CommandParser.parse("Turn on Bluetooth")
        )
    }

    @Test
    fun parsesVolumeCommands() {
        assertEquals(
            ParsedCommand.AdjustVolume(VolumeAction.UP),
            CommandParser.parse("Volume up")
        )
        assertEquals(
            ParsedCommand.AdjustVolume(VolumeAction.SET_PERCENT, 70),
            CommandParser.parse("Set volume to 70%")
        )
        assertEquals(
            ParsedCommand.AdjustVolume(VolumeAction.MUTE),
            CommandParser.parse("Mute")
        )
    }

    @Test
    fun parsesAlarmCommands() {
        val morning = CommandParser.parse("Set an alarm for 7 AM")
        assertEquals(ParsedCommand.SetAlarm(hour24 = 7, minute = 0, label = null), morning)

        val evening = CommandParser.parse("Set an alarm for 8:30 pm called workout")
        assertEquals(ParsedCommand.SetAlarm(hour24 = 20, minute = 30, label = "workout"), evening)

        val midnight = CommandParser.parse("Set alarm for 12 am")
        assertEquals(ParsedCommand.SetAlarm(hour24 = 0, minute = 0, label = null), midnight)
    }

    @Test
    fun parsesTimerCommands() {
        assertEquals(
            ParsedCommand.SetTimer(300, null),
            CommandParser.parse("Set a timer for 5 minutes")
        )
        assertEquals(
            ParsedCommand.SetTimer(5430, "pasta"),
            CommandParser.parse("Start a timer for 1 hour 30 minutes 30 seconds called pasta")
        )
    }

    @Test
    fun parsesBuiltInQaAndMath() {
        assertEquals(ParsedCommand.TellTime, CommandParser.parse("What time is it?"))
        assertEquals(ParsedCommand.CheckBattery, CommandParser.parse("Check my battery level"))
        val math = CommandParser.parse("What is 24 times 15")
        assertTrue(math is ParsedCommand.MathQuery && math.resultFormatted == "360")
    }

    @Test
    fun fallsBackToWebSearch() {
        val explicit = CommandParser.parse("Search Google for best Kotlin Compose tips")
        assertEquals(
            ParsedCommand.WebSearch("best Kotlin Compose tips", autoOpenBrowser = true),
            explicit
        )

        val fallback = CommandParser.parse("Who won the cricket world cup")
        assertEquals(
            ParsedCommand.WebSearch("Who won the cricket world cup", autoOpenBrowser = false),
            fallback
        )
    }
}
