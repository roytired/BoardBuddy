package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.boardbuddy.android.BoardBuddyApplication
import com.boardbuddy.model.ReminderEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import java.time.ZonedDateTime

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BoardBuddyApplication ?: return Result.failure()
        val session = app.container.session.value
            ?: return if (runAttemptCount < 3) Result.retry() else Result.failure()

        val nextDelay: Long? = try {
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
            val nowZoned = ZonedDateTime.now()
            val nowDate = LocalDate(nowZoned.year, nowZoned.monthValue, nowZoned.dayOfMonth)
            val nowMinute = nowZoned.hour * 60 + nowZoned.minute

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
                withContext(NonCancellable) {
                    session.settingsRepository.recordFiredReminderKeys(handledKeys)
                }
            }

            // Exclude all due keys already attempted on this wake-up when calculating the next
            // scheduled trigger so denied POST_NOTIFICATIONS permission never triggers a 15-second
            // background spin loop. Unhandled keys remain unpersisted in SQLite so granting
            // permission later still catches them up on sync/resume.
            val keysExcludedFromNextSchedule = firedKeys + handledKeys + due.map { it.dedupKey }
            val nextTrigger = ReminderEngine.findNextReminderTrigger(
                blocks = blocks,
                overrides = overrides,
                assignments = assignments,
                subjectsById = subjectsById,
                settings = currentSettings,
                today = nowDate,
                currentMinute = nowMinute,
                firedKeys = keysExcludedFromNextSchedule
            )
            ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = nextTrigger,
                remindersMuted = currentSettings.remindersMuted,
                nowZoned = nowZoned,
                minimumDelayMillis = ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }

        // Final non-retrying step: chain next run cleanly with APPEND_OR_REPLACE so a failure
        // after enqueue can never return Result.retry() and chain duplicate BLOCKED nodes.
        try {
            ReminderScheduler.scheduleNextFromRunningWorker(applicationContext, nextDelay)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Swallow so WorkManager does not retry after scheduling/pruning.
        }
        return Result.success()
    }
}
