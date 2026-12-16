package com.boardbuddy.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/**
 * Snapshot powering the Blackboard Ultra `Today` Activity Stream.
 */
data class TodayStreamSummary(
    val todayClasses: List<ScheduleInstance>,
    val nextClass: ScheduleInstance?,
    val overdueAssignments: List<Assignment>,
    val dueTodayAssignments: List<Assignment>,
    val upcomingAssignments: List<Assignment>,
    val completedCount: Int
)

/**
 * Pure deadline urgency, filtering, sorting, reminder CSV, and Today Activity Stream logic.
 */
object AssignmentEngine {

    const val STANDALONE_FILTER_KEY = ""

    fun classifyBucket(
        assignment: Assignment,
        today: LocalDate,
        currentMinute: Int
    ): DeadlineBucket {
        if (assignment.status == AssignmentStatus.DONE) {
            return DeadlineBucket.COMPLETED
        }
        if (assignment.dueDate < today || (assignment.dueDate == today && assignment.dueMinute < currentMinute)) {
            return DeadlineBucket.OVERDUE
        }
        if (assignment.dueDate == today) {
            return DeadlineBucket.DUE_TODAY
        }
        return DeadlineBucket.UPCOMING
    }

    fun relativeDueLabel(
        assignment: Assignment,
        today: LocalDate,
        currentMinute: Int
    ): String {
        val timeText = ScheduleEngine.formatMinuteOfDay(assignment.dueMinute)
        val dateText = ScheduleEngine.formatShortDate(assignment.dueDate)
        if (assignment.status == AssignmentStatus.DONE) {
            return "Completed • $dateText"
        }

        val dayDelta = today.daysUntil(assignment.dueDate)
        return when {
            dayDelta < -1 -> "Overdue by ${-dayDelta} days • $dateText"
            dayDelta == -1 -> "Overdue by 1 day • $dateText"
            dayDelta == 0 && assignment.dueMinute < currentMinute -> "Overdue today • $timeText"
            dayDelta == 0 -> "Due today • $timeText"
            dayDelta == 1 -> "Due tomorrow • $timeText"
            dayDelta in 2..7 -> "Due in $dayDelta days • $dateText"
            else -> "Due $dateText, ${assignment.dueDate.year} • $timeText"
        }
    }

    /**
     * Filters and sorts [assignments].
     * [subjectFilter]: `null` = all subjects, `""` ([STANDALONE_FILTER_KEY]) = standalone only, else matching subject ID.
     */
    fun filterAndSort(
        assignments: List<Assignment>,
        subjectsById: Map<String, Subject>,
        today: LocalDate,
        currentMinute: Int,
        subjectFilter: String? = null,
        statusFilter: AssignmentStatus? = null,
        priorityFilter: AssignmentPriority? = null,
        timeFilter: DeadlineTimeFilter = DeadlineTimeFilter.ALL,
        searchQuery: String = ""
    ): List<Assignment> {
        val query = searchQuery.trim().lowercase()

        return assignments
            .filter { assignment ->
                val matchesSubject = when (subjectFilter) {
                    null -> true
                    STANDALONE_FILTER_KEY -> assignment.subjectId == null
                    else -> assignment.subjectId == subjectFilter
                }
                if (!matchesSubject) return@filter false

                if (statusFilter != null && assignment.status != statusFilter) {
                    return@filter false
                }
                if (priorityFilter != null && assignment.priority != priorityFilter) {
                    return@filter false
                }

                val bucket = classifyBucket(assignment, today, currentMinute)
                val matchesTime = when (timeFilter) {
                    DeadlineTimeFilter.ALL -> true
                    DeadlineTimeFilter.OVERDUE -> bucket == DeadlineBucket.OVERDUE
                    DeadlineTimeFilter.TODAY -> bucket == DeadlineBucket.DUE_TODAY
                    DeadlineTimeFilter.UPCOMING -> bucket == DeadlineBucket.UPCOMING
                    DeadlineTimeFilter.COMPLETED -> bucket == DeadlineBucket.COMPLETED
                }
                if (!matchesTime) return@filter false

                if (query.isNotEmpty()) {
                    val subject = assignment.subjectId?.let { subjectsById[it] }
                    val matchesQuery = assignment.title.lowercase().contains(query) ||
                        assignment.description.lowercase().contains(query) ||
                        (subject?.code?.lowercase()?.contains(query) == true) ||
                        (subject?.name?.lowercase()?.contains(query) == true)
                    if (!matchesQuery) return@filter false
                }

                true
            }
            .sortedWith(
                compareBy<Assignment>(
                    { if (it.status == AssignmentStatus.DONE) 1 else 0 },
                    { it.dueDate },
                    { it.dueMinute },
                    { it.priority.sortWeight },
                    { it.title.lowercase() }
                )
            )
    }

    fun toggleDoneStatus(current: AssignmentStatus): AssignmentStatus =
        if (current == AssignmentStatus.DONE) AssignmentStatus.TODO else AssignmentStatus.DONE

    fun formatReminderOffsetsCsv(offsets: List<Int>?): String? {
        val cleaned = offsets
            ?.filter { it >= 0 }
            ?.distinct()
            ?.sortedDescending()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return cleaned.joinToString(",")
    }

    fun parseReminderOffsetsCsv(csv: String?): List<Int>? {
        val trimmed = csv?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parsed = trimmed.split(',')
            .mapNotNull { token -> token.trim().toIntOrNull()?.takeIf { it >= 0 } }
            .distinct()
            .sortedDescending()
        return parsed.takeIf { it.isNotEmpty() }
    }

    fun buildTodayStream(
        blocks: List<ScheduleBlock>,
        overrides: List<ScheduleOverride>,
        assignments: List<Assignment>,
        subjectsById: Map<String, Subject>,
        today: LocalDate,
        currentMinute: Int,
        upcomingHorizonDays: Int = 7
    ): TodayStreamSummary {
        val todayClasses = ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = today,
            endDate = today
        )
        val nextClass = todayClasses.firstOrNull { it.endMinute > currentMinute }

        val horizonEnd = today.plus(upcomingHorizonDays, DateTimeUnit.DAY)
        val sortedAll = filterAndSort(
            assignments = assignments,
            subjectsById = subjectsById,
            today = today,
            currentMinute = currentMinute
        )

        val overdue = mutableListOf<Assignment>()
        val dueToday = mutableListOf<Assignment>()
        val upcoming = mutableListOf<Assignment>()
        var completed = 0

        for (item in sortedAll) {
            when (classifyBucket(item, today, currentMinute)) {
                DeadlineBucket.OVERDUE -> overdue += item
                DeadlineBucket.DUE_TODAY -> dueToday += item
                DeadlineBucket.UPCOMING -> {
                    if (item.dueDate <= horizonEnd) {
                        upcoming += item
                    }
                }
                DeadlineBucket.COMPLETED -> completed++
            }
        }

        return TodayStreamSummary(
            todayClasses = todayClasses,
            nextClass = nextClass,
            overdueAssignments = overdue,
            dueTodayAssignments = dueToday,
            upcomingAssignments = upcoming,
            completedCount = completed
        )
    }
}
