package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.boardbuddy.android.BoardBuddyApplication
import com.boardbuddy.model.ReminderEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BoardBuddyApplication ?: return Result.failure()
        val session = app.container.session.value
            ?: return if (runAttemptCount < 3) Result.retry() else Result.failure()

        val nextDelay: Long? = try {
            val currentSettings = session.repositories.settings.getSettings()
            if (currentSettings.remindersMuted) {
                return Result.success()
            }

            val snapshot = loadReminderSnapshot(session)

            val due = ReminderEngine.evaluateDueReminders(
                blocks = snapshot.blocks,
                overrides = snapshot.overrides,
                assignments = snapshot.assignments,
                subjectsById = snapshot.subjectsById,
                settings = currentSettings,
                today = snapshot.nowDate,
                currentMinute = snapshot.nowMinute,
                firedKeys = snapshot.firedKeys,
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
                    session.repositories.settings.recordFiredReminderKeys(handledKeys)
                }
            }

            // Exclude all due keys already attempted on this wake-up when calculating the next
            // scheduled trigger so denied POST_NOTIFICATIONS permission never triggers a 15-second
            // background spin loop. Unhandled keys remain unpersisted in SQLite so granting
            // permission later still catches them up on sync/resume.
            val keysExcludedFromNextSchedule = snapshot.firedKeys + handledKeys + due.map { it.dedupKey }
            val nextTrigger = ReminderEngine.findNextReminderTrigger(
                blocks = snapshot.blocks,
                overrides = snapshot.overrides,
                assignments = snapshot.assignments,
                subjectsById = snapshot.subjectsById,
                settings = currentSettings,
                today = snapshot.nowDate,
                currentMinute = snapshot.nowMinute,
                firedKeys = keysExcludedFromNextSchedule
            )
            ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = nextTrigger,
                remindersMuted = currentSettings.remindersMuted,
                nowZoned = snapshot.nowZoned,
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
