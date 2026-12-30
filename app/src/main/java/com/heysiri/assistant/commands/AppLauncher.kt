package com.heysiri.assistant.commands

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import java.util.Locale

/**
 * Resolves and launches installed Android applications using both a curated alias map
 * and dynamic [PackageManager] label search for any app installed on the device.
 */
class AppLauncher(private val context: Context) {

    data class LaunchOutcome(
        val success: Boolean,
        val resolvedName: String,
        val packageName: String? = null,
        val message: String
    )

    private val knownPackages = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "whatsapp business" to "com.whatsapp.w4b",
        "instagram" to "com.instagram.android",
        "facebook" to "com.facebook.katana",
        "messenger" to "com.facebook.orca",
        "spotify" to "com.spotify.music",
        "gmail" to "com.google.android.gm",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "chrome" to "com.android.chrome",
        "browser" to "com.android.chrome",
        "play store" to "com.android.vending",
        "calendar" to "com.google.android.calendar",
        "photos" to "com.google.android.apps.photos",
        "drive" to "com.google.android.apps.docs",
        "telegram" to "org.telegram.messenger",
        "snapchat" to "com.snapchat.android",
        "twitter" to "com.twitter.android",
        "x" to "com.twitter.android",
        "netflix" to "com.netflix.mediaclient",
        "phone" to "com.google.android.dialer",
        "dialer" to "com.google.android.dialer",
        "messages" to "com.google.android.apps.messaging",
        "contacts" to "com.google.android.contacts",
        "calculator" to "com.google.android.calculator",
        "clock" to "com.google.android.deskclock",
        "files" to "com.google.android.apps.nbu.files",
        "paytm" to "net.one97.paytm",
        "gpay" to "com.google.android.apps.nbu.paisa.user",
        "google pay" to "com.google.android.apps.nbu.paisa.user",
        "phonepe" to "com.phonepe.app"
    )

    fun openApp(requestedName: String): LaunchOutcome {
        val cleaned = requestedName.trim().lowercase(Locale.ROOT)
        val pm = context.packageManager

        // Special-case Camera using the standard system intent first.
        if (cleaned == "camera" || cleaned == "selfie camera") {
            val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (cameraIntent.resolveActivity(pm) != null) {
                context.startActivity(cameraIntent)
                return LaunchOutcome(true, "Camera", message = "Opening Camera.")
            }
        }

        // 1. Try curated package alias.
        knownPackages[cleaned]?.let { pkg ->
            pm.getLaunchIntentForPackage(pkg)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(requestedName.replaceFirstChar { it.titlecase() })
                return LaunchOutcome(true, label, pkg, "Opening $label.")
            }
        }

        // 2. Dynamic lookup across all launcher-enabled apps installed on device.
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_DEFAULT_ONLY)

        val exactMatch = activities.firstOrNull { resolveInfo ->
            resolveInfo.loadLabel(pm).toString().equals(requestedName, ignoreCase = true)
        }
        val partialMatch = exactMatch ?: activities.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label.contains(cleaned) || cleaned.contains(label)
        }

        if (partialMatch != null) {
            val pkg = partialMatch.activityInfo.packageName
            val label = partialMatch.loadLabel(pm).toString()
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                context.startActivity(launchIntent)
                return LaunchOutcome(true, label, pkg, "Opening $label.")
            }
        }

        return LaunchOutcome(
            success = false,
            resolvedName = requestedName,
            message = "I couldn't find $requestedName installed on this device."
        )
    }
}
