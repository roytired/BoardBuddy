package com.boardbuddy.android.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import com.boardbuddy.android.BoardBuddyAppContainer
import com.boardbuddy.android.BoardBuddyApplication
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

internal data class ReminderSnapshot(
    val subjectsById: Map<String, Subject>,
    val blocks: List<ScheduleBlock>,
    val overrides: List<ScheduleOverride>,
    val assignments: List<Assignment>,
    val firedKeys: Set<String>,
    val nowZoned: ZonedDateTime,
    val nowDate: LocalDate,
    val nowMinute: Int
)

internal suspend fun loadReminderSnapshot(
    session: BoardBuddyAppContainer.DatabaseSession,
    nowZoned: ZonedDateTime = ZonedDateTime.now()
): ReminderSnapshot {
    val subjectsById = session.repositories.subjects.observeSubjectsWithStats().first()
        .map { it.subject }
        .associateBy { it.id }
    return ReminderSnapshot(
        subjectsById = subjectsById,
        blocks = session.repositories.schedule.observeAllBlocks().first(),
        overrides = session.repositories.schedule.observeAllOverrides().first(),
        assignments = session.repositories.assignments.observeAllAssignments().first(),
        firedKeys = session.repositories.settings.getFiredReminderKeys(),
        nowZoned = nowZoned,
        nowDate = LocalDate(nowZoned.year, nowZoned.monthValue, nowZoned.dayOfMonth),
        nowMinute = nowZoned.hour * 60 + nowZoned.minute
    )
}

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

        val settings = session.repositories.settings.getSettings()
        if (settings.remindersMuted) {
            WorkManager.getInstance(app).cancelUniqueWork(UNIQUE_REMINDER_WORK).await()
            return
        }

        val snapshot = loadReminderSnapshot(session)

        val nextTrigger = ReminderEngine.findNextReminderTrigger(
            blocks = snapshot.blocks,
            overrides = snapshot.overrides,
            assignments = snapshot.assignments,
            subjectsById = snapshot.subjectsById,
            settings = settings,
            today = snapshot.nowDate,
            currentMinute = snapshot.nowMinute,
            firedKeys = snapshot.firedKeys
        )
        val delayMillis = ReminderScheduleMath.computeNextWorkDelayMillis(
            trigger = nextTrigger,
            remindersMuted = settings.remindersMuted,
            nowZoned = snapshot.nowZoned
        )

        val workManager = WorkManager.getInstance(app)
        if (delayMillis == null) {
            workManager.cancelUniqueWork(UNIQUE_REMINDER_WORK).await()
        } else {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_REMINDER_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            ).await()
        }
    }

    /**
     * Self-rescheduling step called ONLY as the final non-retrying step inside [ReminderWorker].
     * Uses [ExistingWorkPolicy.APPEND_OR_REPLACE] after [WorkManager.pruneWork] so the running
     * worker never cancels itself mid-coroutine.
     */
    suspend fun scheduleNextFromRunningWorker(context: Context, delayMillis: Long?) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.pruneWork().await()
        if (delayMillis == null) return

        val clampedDelay = delayMillis.coerceAtLeast(ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(clampedDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(
            UNIQUE_REMINDER_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        ).await()
    }
}
