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
    val triggerEpochMinute: Long,
    val targetId: String? = null,
    val occurrenceDate: LocalDate? = null
)

/**
 * Next upcoming reminder trigger timestamp in local calendar date/minute coordinates.
 */
data class ScheduledReminderTrigger(
    val dedupKey: String,
    val kind: ReminderKind,
    val triggerDate: LocalDate,
    val triggerMinute: Int,
    val triggerEpochMinute: Long
)

/**
 * Pure reminder evaluation engine checking global defaults, per-item overrides,
 * per-date schedule exceptions, and already-fired deduplication keys.
 */
object ReminderEngine {

    fun epochDayMinute(date: LocalDate, minuteOfDay: Int): Long =
        date.toEpochDays() * 1440L + minuteOfDay

    fun epochDayMinuteToLocalDateAndMinute(epochMinute: Long): Pair<LocalDate, Int> {
        val epochDay = epochMinute.floorDiv(1440L)
        val minuteOfDay = (epochMinute - epochDay * 1440L).toInt()
        return LocalDate.fromEpochDays(epochDay.toInt()) to minuteOfDay
    }

    fun findNextReminderTrigger(
        blocks: List<ScheduleBlock>,
        overrides: List<ScheduleOverride>,
        assignments: List<Assignment>,
        subjectsById: Map<String, Subject>,
        settings: AppSettings,
        today: LocalDate,
        currentMinute: Int,
        firedKeys: Set<String>,
        horizonDays: Int = 14,
        lookbackMinutes: Int = 65
    ): ScheduledReminderTrigger? {
        if (settings.remindersMuted) return null

        val nowAbs = epochDayMinute(today, currentMinute)
        val windowStart = nowAbs - lookbackMinutes.coerceAtLeast(0)
        val horizonEndDate = today.plus(horizonDays.coerceAtLeast(1), DateTimeUnit.DAY)
        val horizonEndAbs = epochDayMinute(horizonEndDate, 23 * 60 + 59)

        val candidates = mutableListOf<ScheduledReminderTrigger>()

        val expandedClasses = ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = today,
            endDate = horizonEndDate.plus(maxClassLeadDays(blocks, settings), DateTimeUnit.DAY)
        )
        for (inst in expandedClasses) {
            if (inst.reminderMuted) continue
            val leadMinutes = (inst.reminderMinutesBefore ?: settings.defaultClassReminderMinutes)
                .coerceAtLeast(0)
            val startAbs = epochDayMinute(inst.effectiveDate, inst.startMinute)
            val endAbs = epochDayMinute(inst.effectiveDate, inst.endMinute)
            val triggerAbs = startAbs - leadMinutes
            val key = classDedupKey(inst, leadMinutes)
            if (key !in firedKeys &&
                triggerAbs in windowStart..horizonEndAbs &&
                (triggerAbs >= nowAbs || isWithinClassDeliveryWindow(nowAbs, startAbs, endAbs))
            ) {
                val (triggerDate, triggerMinute) = epochDayMinuteToLocalDateAndMinute(triggerAbs)
                candidates += ScheduledReminderTrigger(
                    dedupKey = key,
                    kind = ReminderKind.CLASS_SESSION,
                    triggerDate = triggerDate,
                    triggerMinute = triggerMinute,
                    triggerEpochMinute = triggerAbs
                )
            }
        }

        for (assignment in assignments) {
            if (assignment.status == AssignmentStatus.DONE || assignment.reminderMuted) continue
            val offsets = assignment.reminderOffsetsMinutes ?: settings.defaultAssignmentReminderOffsets
            val dueAbs = epochDayMinute(assignment.dueDate, assignment.dueMinute)

            for (offset in offsets) {
                if (offset < 0) continue
                val triggerAbs = dueAbs - offset
                val key = assignmentDedupKey(assignment, offset)
                if (key !in firedKeys && triggerAbs in windowStart..horizonEndAbs) {
                    val (triggerDate, triggerMinute) = epochDayMinuteToLocalDateAndMinute(triggerAbs)
                    candidates += ScheduledReminderTrigger(
                        dedupKey = key,
                        kind = ReminderKind.ASSIGNMENT_DEADLINE,
                        triggerDate = triggerDate,
                        triggerMinute = triggerMinute,
                        triggerEpochMinute = triggerAbs
                    )
                }
            }
        }

        return candidates.minWithOrNull(
            compareBy<ScheduledReminderTrigger>({ it.triggerEpochMinute }, { it.dedupKey })
        )
    }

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

        // 1. Evaluate today's and upcoming expanded class blocks covering the largest configured lead time
        //    (respects overrides & cancellations)
        val expandedClasses = ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = today,
            endDate = today.plus(maxClassLeadDays(blocks, settings), DateTimeUnit.DAY)
        )
        for (inst in expandedClasses) {
            if (inst.reminderMuted) continue
            val leadMinutes = (inst.reminderMinutesBefore ?: settings.defaultClassReminderMinutes)
                .coerceAtLeast(0)
            val startAbs = epochDayMinute(inst.effectiveDate, inst.startMinute)
            val endAbs = epochDayMinute(inst.effectiveDate, inst.endMinute)
            val triggerAbs = startAbs - leadMinutes

            if (triggerAbs in windowStart..nowAbs && isWithinClassDeliveryWindow(nowAbs, startAbs, endAbs)) {
                val key = classDedupKey(inst, leadMinutes)
                if (key !in firedKeys) {
                    val timeText = ScheduleEngine.formatTimeRange(inst.startMinute, inst.endMinute)
                    val locationSuffix = inst.location.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    val leadLabel = if (leadMinutes == 0) "Starting now" else "Starts in ${formatLeadLabel(leadMinutes)}"
                    due += DueReminder(
                        dedupKey = key,
                        kind = ReminderKind.CLASS_SESSION,
                        title = "${inst.title} ($leadLabel)",
                        message = "$timeText$locationSuffix",
                        triggerEpochMinute = triggerAbs,
                        targetId = inst.blockId,
                        occurrenceDate = inst.originalOccurrenceDate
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
                    val key = assignmentDedupKey(assignment, offset)
                    if (key !in firedKeys) {
                        val subjectPrefix = subject?.code?.let { "$it • " }.orEmpty()
                        val leadText = if (offset == 0) "Due now" else "Due in ${formatLeadLabel(offset)}"
                        val dueTime = ScheduleEngine.formatMinuteOfDay(assignment.dueMinute)
                        due += DueReminder(
                            dedupKey = key,
                            kind = ReminderKind.ASSIGNMENT_DEADLINE,
                            title = "$subjectPrefix${assignment.title}",
                            message = "$leadText (${ScheduleEngine.formatShortDate(assignment.dueDate)} at $dueTime)",
                            triggerEpochMinute = triggerAbs,
                            targetId = assignment.id,
                            occurrenceDate = null
                        )
                    }
                }
            }
        }

        return due.sortedBy { it.triggerEpochMinute }
    }

    private fun classDedupKey(inst: ScheduleInstance, leadMinutes: Int): String =
        "class:${inst.blockId}:${inst.originalOccurrenceDate}:${inst.effectiveDate}:${inst.startMinute}:$leadMinutes"

    private fun assignmentDedupKey(assignment: Assignment, offset: Int): String =
        "asg:${assignment.id}:${assignment.dueDate}:${assignment.dueMinute}:$offset"

    private fun maxClassLeadDays(blocks: List<ScheduleBlock>, settings: AppSettings): Int {
        val maxLeadMinutes = maxOf(
            settings.defaultClassReminderMinutes.coerceAtLeast(0),
            blocks.maxOfOrNull { (it.reminderMinutesBefore ?: 0).coerceAtLeast(0) } ?: 0
        )
        return ((maxLeadMinutes + 1439) / 1440).coerceAtLeast(1)
    }

    private fun isWithinClassDeliveryWindow(nowAbs: Long, startAbs: Long, endAbs: Long): Boolean =
        if (endAbs > startAbs) nowAbs < endAbs else nowAbs <= startAbs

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
