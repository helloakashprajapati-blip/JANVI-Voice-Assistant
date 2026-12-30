package com.heysiri.assistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.heysiri.assistant.MainActivity
import com.heysiri.assistant.R

object ServiceNotificationHelper {
    const val CHANNEL_WAKE_WORD = "wake_word_channel"
    const val CHANNEL_OVERLAY = "floating_overlay_channel"
    const val NOTIFICATION_ID_WAKE_WORD = 1001
    const val NOTIFICATION_ID_OVERLAY = 1002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val wakeChannel = NotificationChannel(
            CHANNEL_WAKE_WORD,
            context.getString(R.string.notification_channel_wake_word),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_wake_word_desc)
            setShowBadge(false)
        }

        val overlayChannel = NotificationChannel(
            CHANNEL_OVERLAY,
            context.getString(R.string.notification_channel_overlay),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_overlay_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(wakeChannel)
        manager.createNotificationChannel(overlayChannel)
    }

    fun buildWakeWordNotification(context: Context, statusText: String? = null): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val askIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TRIGGER_LISTENING, true)
        }
        val askPending = PendingIntent.getActivity(
            context,
            11,
            askIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, WakeWordService::class.java).apply {
            action = WakeWordService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            12,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_WAKE_WORD)
            .setSmallIcon(R.drawable.ic_mic_notification)
            .setContentTitle(context.getString(R.string.notification_listening_title))
            .setContentText(statusText ?: context.getString(R.string.notification_listening_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, context.getString(R.string.action_ask), askPending)
            .addAction(0, context.getString(R.string.action_stop), stopPending)
            .build()
    }

    fun buildOverlayNotification(context: Context): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            20,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            21,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_mic_notification)
            .setContentTitle(context.getString(R.string.notification_overlay_title))
            .setContentText(context.getString(R.string.notification_overlay_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, context.getString(R.string.action_stop), stopPending)
            .build()
    }
}
