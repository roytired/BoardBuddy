package com.boardbuddy.android.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.boardbuddy.android.MainActivity
import com.boardbuddy.model.DueReminder
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.ReminderKind
import com.boardbuddy.ui.BoardBuddyDeepLink
import kotlinx.datetime.LocalDate

object ReminderDeepLinkIntent {
    const val EXTRA_REMINDER_KIND = "com.boardbuddy.extra.REMINDER_KIND"
    const val EXTRA_TARGET_ID = "com.boardbuddy.extra.TARGET_ID"
    const val EXTRA_OCCURRENCE_DATE = "com.boardbuddy.extra.OCCURRENCE_DATE"

    private const val KIND_TEST = "TEST"

    fun buildReminderPendingIntent(
        context: Context,
        reminder: DueReminder,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REMINDER_KIND, reminder.kind.name)
            reminder.targetId?.let { putExtra(EXTRA_TARGET_ID, it) }
            reminder.occurrenceDate?.let { putExtra(EXTRA_OCCURRENCE_DATE, it.toString()) }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildTestPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REMINDER_KIND, KIND_TEST)
        }
        return PendingIntent.getActivity(
            context,
            ReminderScheduleMath.TEST_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Parses a notification deep link and strips its extras immediately so Activity
     * recreation or rotation does not re-open the destination.
     */
    fun parseAndConsumeDeepLink(intent: Intent?): BoardBuddyDeepLink? {
        if (intent == null) return null
        val launchedFromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val kindRaw = intent.getStringExtra(EXTRA_REMINDER_KIND)
        val targetId = intent.getStringExtra(EXTRA_TARGET_ID)
        val occurrenceDateRaw = intent.getStringExtra(EXTRA_OCCURRENCE_DATE)

        intent.removeExtra(EXTRA_REMINDER_KIND)
        intent.removeExtra(EXTRA_TARGET_ID)
        intent.removeExtra(EXTRA_OCCURRENCE_DATE)

        return parseDeepLinkPayload(
            kindRaw = kindRaw,
            targetId = targetId,
            occurrenceDateRaw = occurrenceDateRaw,
            launchedFromHistory = launchedFromHistory
        )
    }

    internal fun parseDeepLinkPayload(
        kindRaw: String?,
        targetId: String?,
        occurrenceDateRaw: String?,
        launchedFromHistory: Boolean
    ): BoardBuddyDeepLink? {
        if (launchedFromHistory || kindRaw == null) return null

        return when (kindRaw) {
            ReminderKind.CLASS_SESSION.name -> {
                val parsedDate = occurrenceDateRaw?.let { raw ->
                    runCatching { LocalDate.parse(raw) }.getOrNull()
                }
                if (!targetId.isNullOrBlank() && parsedDate != null) {
                    BoardBuddyDeepLink.OpenScheduleBlock(
                        blockId = targetId,
                        originalOccurrenceDate = parsedDate
                    )
                } else {
                    BoardBuddyDeepLink.OpenDestination(NavDestination.SCHEDULE)
                }
            }
            ReminderKind.ASSIGNMENT_DEADLINE.name -> {
                if (!targetId.isNullOrBlank()) {
                    BoardBuddyDeepLink.OpenAssignment(assignmentId = targetId)
                } else {
                    BoardBuddyDeepLink.OpenDestination(NavDestination.DEADLINES)
                }
            }
            KIND_TEST -> BoardBuddyDeepLink.OpenDestination(NavDestination.TODAY)
            else -> null
        }
    }
}
