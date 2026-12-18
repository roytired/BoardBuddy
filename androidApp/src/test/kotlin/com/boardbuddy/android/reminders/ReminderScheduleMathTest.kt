package com.boardbuddy.android.reminders

import com.boardbuddy.model.ReminderKind
import com.boardbuddy.model.ScheduledReminderTrigger
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleMathTest {

    @Test
    fun computeWallClockDelayMillisHandlesSameDayAndDstSpringForwardWithoutDrift() {
        val nyZone = ZoneId.of("America/New_York")

        // Normal winter time: 2026-12-18 08:30 -> target 10:00 = 90 minutes
        val nowNormal = ZonedDateTime.of(2026, 12, 18, 8, 30, 0, 0, nyZone)
        val delayNormal = ReminderScheduleMath.computeWallClockDelayMillis(
            triggerDate = LocalDate(2026, 12, 18),
            triggerMinute = 10 * 60,
            nowZoned = nowNormal
        )
        assertEquals(90L * 60L * 1000L, delayNormal)

        // US Spring-Forward DST transition on 2026-03-08 (2:00 AM jumps to 3:00 AM):
        // Target 2026-03-09 09:00 from 2026-03-08 01:00 is 31 elapsed hours (not 32h).
        val beforeSpringForward = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, nyZone)
        val delayAcrossSpringForward = ReminderScheduleMath.computeWallClockDelayMillis(
            triggerDate = LocalDate(2026, 3, 9),
            triggerMinute = 9 * 60,
            nowZoned = beforeSpringForward
        )
        assertEquals(31L * 60L * 60L * 1000L, delayAcrossSpringForward)

        // US Fall-Back DST transition on 2026-11-01 (2:00 AM repeats):
        // Target 2026-11-02 09:00 from 2026-11-01 00:00 is 34 elapsed hours (not 33h).
        val beforeFallBack = ZonedDateTime.of(2026, 11, 1, 0, 0, 0, 0, nyZone)
        val delayAcrossFallBack = ReminderScheduleMath.computeWallClockDelayMillis(
            triggerDate = LocalDate(2026, 11, 2),
            triggerMinute = 9 * 60,
            nowZoned = beforeFallBack
        )
        assertEquals(34L * 60L * 60L * 1000L, delayAcrossFallBack)
    }

    @Test
    fun computeNextWorkDelayMillisHandlesMutedNullTriggerAndChainedMinimumFloor() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, zone)

        val trigger = ScheduledReminderTrigger(
            dedupKey = "asg:1:2026-12-18:605:0",
            kind = ReminderKind.ASSIGNMENT_DEADLINE,
            triggerDate = LocalDate(2026, 12, 18),
            triggerMinute = 10 * 60 + 5,
            triggerEpochMinute = 0L
        )

        // Muted -> null (cancels scheduled work)
        assertNull(
            ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = trigger,
                remindersMuted = true,
                nowZoned = now
            )
        )

        // Null trigger when unmuted -> 24h fallback recheck
        assertEquals(
            ReminderScheduleMath.FALLBACK_RECHECK_DELAY_MILLIS,
            ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = null,
                remindersMuted = false,
                nowZoned = now
            )
        )

        // Past/immediate trigger with chained minimum delay clamps cleanly to 15s floor
        val pastTrigger = trigger.copy(triggerMinute = 9 * 60 + 50)
        assertEquals(
            ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS,
            ReminderScheduleMath.computeNextWorkDelayMillis(
                trigger = pastTrigger,
                remindersMuted = false,
                nowZoned = now,
                minimumDelayMillis = ReminderScheduleMath.MIN_CHAINED_WORKER_DELAY_MILLIS
            )
        )
    }

    @Test
    fun notificationIdForKeyIsDeterministicInValidRangeAndNeverCollidesWithTestId() {
        val keys = listOf(
            "class:blk-1:2026-12-18:2026-12-18:540:15",
            "asg:asg-1:2026-12-18:1439:60",
            "class:blk-2:2026-12-19:2026-12-19:600:0"
        )
        for (key in keys) {
            val id1 = ReminderScheduleMath.notificationIdForKey(key)
            val id2 = ReminderScheduleMath.notificationIdForKey(key)
            assertEquals(id1, id2)
            assertNotEquals(ReminderScheduleMath.TEST_NOTIFICATION_ID, id1)
            assert(id1 in 1000..8999)
        }
    }
}
