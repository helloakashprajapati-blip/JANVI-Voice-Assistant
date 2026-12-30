# JANVI — Android Voice Assistant (Kotlin + Jetpack Compose)

A sleek, iOS-inspired Android voice assistant named **JANVI**, built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Foreground Services**, and **WindowManager Compose Overlays**.

## Features

1. **Custom Wake-Word ("Janvi") & Floating Orb**
   - **Background Wake-Word Service** (`WakeWordService`, `foregroundServiceType="microphone"`) listens continuously for `"Janvi"`, `"Hey Janvi"`, `"Hi Janvi"`, `"Okay Janvi"`, `"Suno Janvi"`, and common phonetic spellings (`"Jaanvi"`, `"Janvee"`, `"Jhanvi"`, `"Janavi"`).
   - Supports inline commands such as `"Janvi, open YouTube"` or `"Hey Janvi, turn on flashlight"`.
   - **Floating Trigger Orb** (`FloatingOverlayService`, `SYSTEM_ALERT_WINDOW`) floats a draggable, glowing Compose orb above other apps.
   - Pluggable `WakeWordDetector` interface so you can optionally swap in offline **Vosk** or **Picovoice Porcupine**.

2. **Speech-to-Text (STT) & Text-to-Speech (TTS)**
   - Live partial transcripts and normalized RMS amplitude callbacks via `SpeechToTextManager`.
   - Smooth voice replies via `TextToSpeechManager`, preferring the highest-quality installed voice.
   - Automatic wake-word pause/resume to prevent microphone contention and TTS self-triggering.

3. **Commands (Action Handler)**
   - **Open Apps**: `"Open YouTube"`, `"Open WhatsApp"`, `"Open Camera"`, or any installed launcher app discovered dynamically via `PackageManager`.
   - **Phone Calls**: `"Call Mom"` (via `ContactsContract` lookup) or `"Call +91 98765 43210"` (`ACTION_CALL` when permitted, safe `ACTION_DIAL` fallback otherwise).
   - **Device Settings**: `"Turn on flashlight"`, `"Turn off torch"`, `"Toggle flashlight"`, `"Open Wi-Fi settings"`, `"Open Bluetooth settings"`, `"Volume up/down"`, `"Set volume to 70%"`, `"Mute"`.
   - **Alarms & Timers**: `"Set an alarm for 7 AM"`, `"Set an alarm for 8:30 PM called workout"`, `"Set a timer for 5 minutes"`.
   - **Q&A & Web Search**: Current time/date, battery level, basic math (`"What is 24 times 15"`), jokes, and Google Search fallback cards.

4. **Dark Glass Animated UI**
   - **SiriOrb**: Multi-layer Canvas animation with swirling iridescent ribbons that react to audio level and state.
   - **VoiceWaveform**: Multi-ribbon harmonic sine waveform synced to listening and speaking energy.
   - **SiriBottomOverlay**: Translucent dark bottom sheet showing live transcript, assistant reply, rich `QuickAnswerCard`, waveform, and orb.
   - Includes a typed command bar so you can test every command without a microphone.

## Download APK via GitHub Actions

Every push to `main` (or manual trigger in the **Actions** tab) runs `.github/workflows/build-apk.yml`:
1. Runs all unit tests (`testDebugUnitTest`).
2. Builds `app/build/outputs/apk/debug/app-debug.apk`.
3. Uploads the APK artifact named **`JANVI-Assistant-Debug-APK`**.

Download the ZIP from the workflow run, extract `app-debug.apk`, and install it on your Android phone (enable *Install unknown apps*).

## Building Locally

Open this folder in **Android Studio (Ladybug or newer)** with JDK 17/21 and Android SDK 35, or run:

```bash
gradle testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
