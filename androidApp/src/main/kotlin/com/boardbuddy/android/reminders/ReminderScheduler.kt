package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.boardbuddy.android.BoardBuddyApplication
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val UNIQUE_REMINDER_WORK = "boardbuddy_reminder_sync"

    fun syncScheduleAsync(context: Context) {
        val app = context.applicationContext as? BoardBuddyApplication ?: return
        app.container.reminderScope.launch {
            runCatching { syncScheduleNow(app) }
        }
    }

    /**
     * External schedule recalculation (app startup, onResume, data edits, backup restore,
     * boot/timezone receivers). Safe to use [ExistingWorkPolicy.REPLACE] here because it is
     * never invoked from inside the running [ReminderWorker].
     */
    suspend fun syncScheduleNow(context: Context) {
        val app = context.applicationContext as? BoardBuddyApplication ?: return
        val session = app.container.session.value ?: return

        val settings = session.settingsRepository.getSettings()
        if (settings.remindersMuted) {
            WorkManager.getInstance(app).cancelUniqueWork(UNIQUE_REMINDER_WORK)
            return
        }

        val subjectsById = session.subjectRepository.observeSubjectsWithStats().first()
            .map { it.subject }
            .associateBy { it.id }
        val blocks = session.scheduleRepository.observeAllBlocks().first()
        val overrides = session.scheduleRepository.observeAllOverrides().first()
        val assignments = session.assignmentRepository.observeAllAssignments().first()
        val firedKeys = session.settingsRepository.getFiredReminderKeys()
        val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()

        val nextTrigger = ReminderEngine.findNextReminderTrigger(
            blocks = blocks,
            overrides = overrides,
            assignments = assignments,
            subjectsById = subjectsById,
            settings = settings,
            today = nowDate,
            currentMinute = nowMinute,
            firedKeys = firedKeys
        )
        val delayMillis = ReminderScheduleMath.computeNextWorkDelayMillis(
            trigger = nextTrigger,
            remindersMuted = settings.remindersMuted,
            nowZoned = ZonedDateTime.now()
        )

        val workManager = WorkManager.getInstance(app)
        if (delayMillis == null) {
            workManager.cancelUniqueWork(UNIQUE_REMINDER_WORK)
        } else {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_REMINDER_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    /**
     * Self-rescheduling step called ONLY as the final non-retrying step inside [ReminderWorker].
     * Uses [ExistingWorkPolicy.APPEND_OR_REPLACE] after [WorkManager.pruneWork] so the running
     * worker never cancels itself mid-coroutine.
     */
    fun scheduleNextFromRunningWorker(context: Context, delayMillis: Long?) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.pruneWork()
        if (delayMillis == null) return

        val clampedDelay = delayMillis.coerceAtLeast(ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(clampedDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(
            UNIQUE_REMINDER_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }
}
