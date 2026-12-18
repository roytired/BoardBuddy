package com.boardbuddy.android.reminders

import com.boardbuddy.model.ScheduledReminderTrigger
import kotlinx.datetime.LocalDate
import java.time.Duration
import java.time.LocalDate as JavaLocalDate
import java.time.LocalTime as JavaLocalTime
import java.time.ZonedDateTime

object ReminderScheduleMath {
    const val FALLBACK_RECHECK_DELAY_MILLIS: Long = 24L * 60L * 60L * 1000L
    const val MIN_CHAINED_WORKER_DELAY_MILLIS: Long = 15_000L
    const val TEST_NOTIFICATION_ID: Int = 9001

    /**
     * Computes exact wall-clock delay in milliseconds using [LocalDate] + minute-of-day
     * inside [nowZoned]'s zone so DST spring-forward/fall-back transitions never drift.
     */
    fun computeWallClockDelayMillis(
        triggerDate: LocalDate,
        triggerMinute: Int,
        nowZoned: ZonedDateTime
    ): Long {
        val javaDate = JavaLocalDate.of(
            triggerDate.year,
            triggerDate.month.ordinal + 1,
            triggerDate.day
        )
        val clampedMinute = triggerMinute.coerceIn(0, 1439)
        val javaTime = JavaLocalTime.of(clampedMinute / 60, clampedMinute % 60)
        val targetZoned = ZonedDateTime.of(javaDate, javaTime, nowZoned.zone)
        return Duration.between(nowZoned, targetZoned).toMillis().coerceAtLeast(0L)
    }

    fun computeNextWorkDelayMillis(
        trigger: ScheduledReminderTrigger?,
        remindersMuted: Boolean,
        nowZoned: ZonedDateTime,
        minimumDelayMillis: Long = 0L
    ): Long? {
        if (remindersMuted) return null
        if (trigger == null) return FALLBACK_RECHECK_DELAY_MILLIS
        val rawDelay = computeWallClockDelayMillis(
            triggerDate = trigger.triggerDate,
            triggerMinute = trigger.triggerMinute,
            nowZoned = nowZoned
        )
        return rawDelay.coerceAtLeast(minimumDelayMillis.coerceAtLeast(0L))
    }

    fun notificationIdForKey(dedupKey: String): Int {
        return (dedupKey.hashCode() and 0x7FFFFFFF) % 8000 + 1000
    }
}
