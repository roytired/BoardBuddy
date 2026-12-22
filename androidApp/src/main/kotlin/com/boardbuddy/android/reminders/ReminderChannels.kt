package com.boardbuddy.android.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat

object ReminderChannels {
    const val CHANNEL_CLASS_REMINDERS = "boardbuddy_class_reminders"
    const val CHANNEL_DEADLINE_REMINDERS = "boardbuddy_deadline_reminders"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val classChannel = NotificationChannel(
            CHANNEL_CLASS_REMINDERS,
            "Class Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Offline alerts before scheduled classes and study blocks."
        }

        val deadlineChannel = NotificationChannel(
            CHANNEL_DEADLINE_REMINDERS,
            "Assignment Deadlines",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Offline alerts for upcoming assignment and exam deadlines."
        }

        manager.createNotificationChannel(classChannel)
        manager.createNotificationChannel(deadlineChannel)
    }

    fun isChannelEnabled(context: Context, channelId: String): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val channel = manager.getNotificationChannel(channelId) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun areAnyReminderChannelsEnabled(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }
        return isChannelEnabled(context, CHANNEL_CLASS_REMINDERS) ||
            isChannelEnabled(context, CHANNEL_DEADLINE_REMINDERS)
    }
}
