package com.boardbuddy.android.reminders

import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.ReminderKind
import com.boardbuddy.ui.BoardBuddyDeepLink
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderDeepLinkIntentTest {

    @Test
    fun parseDeepLinkPayloadHandlesClassSessionValidAndFallback() {
        val valid = ReminderDeepLinkIntent.parseDeepLinkPayload(
            kindRaw = ReminderKind.CLASS_SESSION.name,
            targetId = "blk-42",
            occurrenceDateRaw = "2026-12-22",
            launchedFromHistory = false
        )
        assertEquals(
            BoardBuddyDeepLink.OpenScheduleBlock(
                blockId = "blk-42",
                originalOccurrenceDate = LocalDate(2026, 12, 22)
            ),
            valid
        )

        val missingDateFallback = ReminderDeepLinkIntent.parseDeepLinkPayload(
            kindRaw = ReminderKind.CLASS_SESSION.name,
            targetId = "blk-42",
            occurrenceDateRaw = "invalid-date",
            launchedFromHistory = false
        )
        assertEquals(BoardBuddyDeepLink.OpenDestination(NavDestination.SCHEDULE), missingDateFallback)
    }

    @Test
    fun parseDeepLinkPayloadHandlesAssignmentDeadlineValidAndFallback() {
        val valid = ReminderDeepLinkIntent.parseDeepLinkPayload(
            kindRaw = ReminderKind.ASSIGNMENT_DEADLINE.name,
            targetId = "asg-99",
            occurrenceDateRaw = null,
            launchedFromHistory = false
        )
        assertEquals(BoardBuddyDeepLink.OpenAssignment(assignmentId = "asg-99"), valid)

        val blankIdFallback = ReminderDeepLinkIntent.parseDeepLinkPayload(
            kindRaw = ReminderKind.ASSIGNMENT_DEADLINE.name,
            targetId = "  ",
            occurrenceDateRaw = null,
            launchedFromHistory = false
        )
        assertEquals(BoardBuddyDeepLink.OpenDestination(NavDestination.DEADLINES), blankIdFallback)
    }

    @Test
    fun parseDeepLinkPayloadHandlesTestUnknownAndLaunchedFromHistory() {
        assertEquals(
            BoardBuddyDeepLink.OpenDestination(NavDestination.TODAY),
            ReminderDeepLinkIntent.parseDeepLinkPayload(
                kindRaw = "TEST",
                targetId = null,
                occurrenceDateRaw = null,
                launchedFromHistory = false
            )
        )

        assertNull(
            ReminderDeepLinkIntent.parseDeepLinkPayload(
                kindRaw = "UNKNOWN",
                targetId = "id-1",
                occurrenceDateRaw = null,
                launchedFromHistory = false
            )
        )

        assertNull(
            ReminderDeepLinkIntent.parseDeepLinkPayload(
                kindRaw = ReminderKind.ASSIGNMENT_DEADLINE.name,
                targetId = "asg-99",
                occurrenceDateRaw = null,
                launchedFromHistory = true
            )
        )
    }
}
