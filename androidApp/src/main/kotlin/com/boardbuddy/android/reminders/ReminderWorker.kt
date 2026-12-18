package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.boardbuddy.android.BoardBuddyApplication
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BoardBuddyApplication ?: return Result.failure()
        val session = app.container.session.value
            ?: return if (runAttemptCount < 3) Result.retry() else Result.failure()

        return try {
            val currentSettings = session.settingsRepository.getSettings()
            if (currentSettings.remindersMuted) {
                return Result.success()
            }

            val subjectsById = session.subjectRepository.observeSubjectsWithStats().first()
                .map { it.subject }
                .associateBy { it.id }
            val blocks = session.scheduleRepository.observeAllBlocks().first()
            val overrides = session.scheduleRepository.observeAllOverrides().first()
            val assignments = session.assignmentRepository.observeAllAssignments().first()
            val firedKeys = session.settingsRepository.getFiredReminderKeys()
            val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()

            val due = ReminderEngine.evaluateDueReminders(
                blocks = blocks,
                overrides = overrides,
                assignments = assignments,
                subjectsById = subjectsById,
                settings = currentSettings,
                today = nowDate,
                currentMinute = nowMinute,
                firedKeys = firedKeys,
                lookbackMinutes = 65
            )

            val handledKeys = mutableSetOf<String>()
            for (reminder in due) {
                when (ReminderNotifier.postReminder(applicationContext, reminder)) {
                    NotificationDispatchResult.Posted,
                    NotificationDispatchResult.DisabledInSettings -> handledKeys += reminder.dedupKey
                    NotificationDispatchResult.PermissionRequired,
                    is NotificationDispatchResult.Failed -> Unit
                }
            }

            if (handledKeys.isNotEmpty()) {
                session.settingsRepository.recordFiredReminderKeys(handledKeys)
            }

            val updatedFiredKeys = firedKeys + handledKeys
            val nextTrigger = ReminderEngine.findNextReminderTrigger(
                blocks = blocks,
                overrides = overrides,
                assignments = assignments,
                subjectsById = subjectsById,
                settings = currentSettings,
                today = nowDate,
                currentMinute = nowMinute,
                firedKeys = updatedFiredKeys
            )
            val nextDelay = ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = nextTrigger,
                remindersMuted = currentSettings.remindersMuted,
                nowZoned = ZonedDateTime.now(),
                minimumDelayMillis = ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS
            )

            // Final non-retrying step: chain next run cleanly with APPEND_OR_REPLACE.
            ReminderScheduler.scheduleNextFromRunningWorker(applicationContext, nextDelay)
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
