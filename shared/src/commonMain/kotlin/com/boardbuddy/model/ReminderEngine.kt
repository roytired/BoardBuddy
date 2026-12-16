package com.boardbuddy.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

enum class ReminderKind {
    CLASS_SESSION,
    ASSIGNMENT_DEADLINE
}

/**
 * A deduplicated offline notification ready to fire on the desktop tray or mobile notifier.
 */
data class DueReminder(
    val dedupKey: String,
    val kind: ReminderKind,
    val title: String,
    val message: String,
    val triggerEpochMinute: Long
)

/**
 * Pure reminder evaluation engine checking global defaults, per-item overrides,
 * per-date schedule exceptions, and already-fired deduplication keys.
 */
object ReminderEngine {

    fun epochDayMinute(date: LocalDate, minuteOfDay: Int): Long =
        date.toEpochDays() * 1440L + minuteOfDay

    fun evaluateDueReminders(
        blocks: List<ScheduleBlock>,
        overrides: List<ScheduleOverride>,
        assignments: List<Assignment>,
        subjectsById: Map<String, Subject>,
        settings: AppSettings,
        today: LocalDate,
        currentMinute: Int,
        firedKeys: Set<String>,
        lookbackMinutes: Int = 5
    ): List<DueReminder> {
        if (settings.remindersMuted) return emptyList()

        val nowAbs = epochDayMinute(today, currentMinute)
        val windowStart = nowAbs - lookbackMinutes.coerceAtLeast(0)
        val due = mutableListOf<DueReminder>()

        // 1. Evaluate today's and early-tomorrow's expanded class blocks (respects overrides & cancellations)
        val expandedClasses = ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = today,
            endDate = today.plus(1, DateTimeUnit.DAY)
        )
        for (inst in expandedClasses) {
            if (inst.reminderMuted) continue
            val leadMinutes = (inst.reminderMinutesBefore ?: settings.defaultClassReminderMinutes)
                .coerceAtLeast(0)
            val startAbs = epochDayMinute(inst.effectiveDate, inst.startMinute)
            val triggerAbs = startAbs - leadMinutes

            if (triggerAbs in windowStart..nowAbs && nowAbs <= startAbs) {
                val key = "class:${inst.blockId}:${inst.originalOccurrenceDate}:${inst.effectiveDate}:${inst.startMinute}:$leadMinutes"
                if (key !in firedKeys) {
                    val timeText = ScheduleEngine.formatTimeRange(inst.startMinute, inst.endMinute)
                    val locationSuffix = inst.location.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    val leadLabel = if (leadMinutes == 0) "Starting now" else "Starts in ${formatLeadLabel(leadMinutes)}"
                    due += DueReminder(
                        dedupKey = key,
                        kind = ReminderKind.CLASS_SESSION,
                        title = "${inst.title} ($leadLabel)",
                        message = "$timeText$locationSuffix",
                        triggerEpochMinute = triggerAbs
                    )
                }
            }
        }

        // 2. Evaluate open assignments against custom or default lead offsets
        for (assignment in assignments) {
            if (assignment.status == AssignmentStatus.DONE || assignment.reminderMuted) continue
            val offsets = assignment.reminderOffsetsMinutes ?: settings.defaultAssignmentReminderOffsets
            val dueAbs = epochDayMinute(assignment.dueDate, assignment.dueMinute)
            val subject = assignment.subjectId?.let { subjectsById[it] }

            for (offset in offsets) {
                if (offset < 0) continue
                val triggerAbs = dueAbs - offset
                if (triggerAbs in windowStart..nowAbs) {
                    val key = "asg:${assignment.id}:${assignment.dueDate}:${assignment.dueMinute}:$offset"
                    if (key !in firedKeys) {
                        val subjectPrefix = subject?.code?.let { "$it • " }.orEmpty()
                        val leadText = if (offset == 0) "Due now" else "Due in ${formatLeadLabel(offset)}"
                        val dueTime = ScheduleEngine.formatMinuteOfDay(assignment.dueMinute)
                        due += DueReminder(
                            dedupKey = key,
                            kind = ReminderKind.ASSIGNMENT_DEADLINE,
                            title = "$subjectPrefix${assignment.title}",
                            message = "$leadText (${ScheduleEngine.formatShortDate(assignment.dueDate)} at $dueTime)",
                            triggerEpochMinute = triggerAbs
                        )
                    }
                }
            }
        }

        return due.sortedBy { it.triggerEpochMinute }
    }

    fun formatLeadLabel(minutes: Int): String = when {
        minutes <= 0 -> "now"
        minutes % 1440 == 0 -> {
            val days = minutes / 1440
            if (days == 1) "1 day" else "$days days"
        }
        minutes % 60 == 0 -> {
            val hours = minutes / 60
            if (hours == 1) "1 hour" else "$hours hours"
        }
        else -> "$minutes min"
    }
}
