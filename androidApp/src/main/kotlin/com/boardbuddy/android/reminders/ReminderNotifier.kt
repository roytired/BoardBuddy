package com.boardbuddy.android.reminders

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.boardbuddy.android.R
import com.boardbuddy.model.DueReminder
import com.boardbuddy.model.ReminderKind

sealed interface NotificationDispatchResult {
    data object Posted : NotificationDispatchResult
    data object PermissionRequired : NotificationDispatchResult
    data object DisabledInSettings : NotificationDispatchResult
    data class Failed(val reason: String) : NotificationDispatchResult
}

object ReminderNotifier {

    fun postReminder(context: Context, reminder: DueReminder): NotificationDispatchResult {
        ReminderChannels.ensureChannels(context)
        val channelId = when (reminder.kind) {
            ReminderKind.CLASS_SESSION -> ReminderChannels.CHANNEL_CLASS_REMINDERS
            ReminderKind.ASSIGNMENT_DEADLINE -> ReminderChannels.CHANNEL_DEADLINE_REMINDERS
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return NotificationDispatchResult.PermissionRequired
        }

        if (!ReminderChannels.isChannelEnabled(context, channelId)) {
            return NotificationDispatchResult.DisabledInSettings
        }

        val notificationId = ReminderScheduleMath.notificationIdForKey(reminder.dedupKey)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_boardbuddy)
            .setContentTitle(reminder.title)
            .setContentText(reminder.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(
                ReminderDeepLinkIntent.buildReminderPendingIntent(
                    context = context,
                    reminder = reminder,
                    requestCode = notificationId
                )
            )
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            NotificationDispatchResult.Posted
        } catch (_: SecurityException) {
            NotificationDispatchResult.PermissionRequired
        } catch (t: Throwable) {
            NotificationDispatchResult.Failed(t.message ?: "Failed to post notification.")
        }
    }

    fun postTestNotification(context: Context): NotificationDispatchResult {
        ReminderChannels.ensureChannels(context)
        val channelId = ReminderChannels.CHANNEL_CLASS_REMINDERS

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return NotificationDispatchResult.PermissionRequired
        }

        if (!ReminderChannels.isChannelEnabled(context, channelId)) {
            return NotificationDispatchResult.DisabledInSettings
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_boardbuddy)
            .setContentTitle("BoardBuddy Test Reminder")
            .setContentText("Offline Android reminders are ready.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(ReminderDeepLinkIntent.buildTestPendingIntent(context))
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify(ReminderScheduleMath.TEST_NOTIFICATION_ID, notification)
            NotificationDispatchResult.Posted
        } catch (_: SecurityException) {
            NotificationDispatchResult.PermissionRequired
        } catch (t: Throwable) {
            NotificationDispatchResult.Failed(t.message ?: "Failed to post notification.")
        }
    }
}
