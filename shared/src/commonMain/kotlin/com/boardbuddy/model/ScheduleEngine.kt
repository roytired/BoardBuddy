package com.boardbuddy.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Pure schedule expansion, overlap detection, column layout, time-nudge, and formatting helpers.
 */
object ScheduleEngine {

    private val shortDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val fullDays = listOf(
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday",
        "Sunday"
    )
    private val shortMonths = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    /** ISO weekday number: 1 = Monday .. 7 = Sunday. */
    fun isoDayOfWeek(date: LocalDate): Int = date.dayOfWeek.ordinal + 1

    fun weekStartMonday(date: LocalDate): LocalDate {
        val offset = isoDayOfWeek(date) - 1
        return date.minus(offset, DateTimeUnit.DAY)
    }

    fun weekDates(weekStart: LocalDate): List<LocalDate> =
        (0 until 7).map { weekStart.plus(it, DateTimeUnit.DAY) }

    fun dayOfWeekShortLabel(isoDay: Int): String =
        shortDays.getOrElse((isoDay - 1).coerceIn(0, 6)) { "Mon" }

    fun dayOfWeekFullLabel(isoDay: Int): String =
        fullDays.getOrElse((isoDay - 1).coerceIn(0, 6)) { "Monday" }

    fun formatShortDate(date: LocalDate): String =
        "${shortMonths[date.month.ordinal]} ${date.day}"

    fun formatWeekRange(weekStart: LocalDate): String {
        val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
        return if (weekStart.year == weekEnd.year) {
            if (weekStart.month == weekEnd.month) {
                "${shortMonths[weekStart.month.ordinal]} ${weekStart.day} – ${weekEnd.day}, ${weekEnd.year}"
            } else {
                "${formatShortDate(weekStart)} – ${formatShortDate(weekEnd)}, ${weekEnd.year}"
            }
        } else {
            "${formatShortDate(weekStart)}, ${weekStart.year} – ${formatShortDate(weekEnd)}, ${weekEnd.year}"
        }
    }

    fun formatMinuteOfDay(minute: Int): String {
        val clamped = minute.coerceIn(0, 1440)
        val normalized = if (clamped == 1440) 0 else clamped
        val hour24 = normalized / 60
        val min = normalized % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minText = min.toString().padStart(2, '0')
        return "$hour12:$minText $period"
    }

    fun formatTimeRange(startMinute: Int, endMinute: Int): String =
        "${formatMinuteOfDay(startMinute)} – ${formatMinuteOfDay(endMinute)}"

    /**
     * Nudges start and/or end minutes while clamping to [0, 1440] and maintaining [minDuration].
     */
    fun nudgeRange(
        startMinute: Int,
        endMinute: Int,
        startDelta: Int = 0,
        endDelta: Int = 0,
        minDuration: Int = 15
    ): Pair<Int, Int> {
        var newStart = (startMinute + startDelta).coerceIn(0, 1440 - minDuration)
        var newEnd = (endMinute + endDelta).coerceIn(minDuration, 1440)
        if (newEnd - newStart < minDuration) {
            if (startDelta != 0 && endDelta == 0) {
                newStart = (newEnd - minDuration).coerceAtLeast(0)
            } else {
                newEnd = (newStart + minDuration).coerceAtMost(1440)
            }
        }
        return newStart to newEnd
    }

    /**
     * Shifts both start and end by [delta] while preserving exact block duration inside [0, 1440].
     */
    fun shiftRange(startMinute: Int, endMinute: Int, delta: Int): Pair<Int, Int> {
        val duration = (endMinute - startMinute).coerceIn(15, 1440)
        val clampedStart = (startMinute + delta).coerceIn(0, 1440 - duration)
        return clampedStart to (clampedStart + duration)
    }

    /**
     * Applies [durationMinutes] starting at [startMinute], pulling [startMinute] earlier when
     * the requested duration would otherwise run past midnight (`1440`).
     */
    fun applyDurationPreset(startMinute: Int, durationMinutes: Int): Pair<Int, Int> {
        val clampedDuration = durationMinutes.coerceIn(15, 1440)
        val clampedStart = startMinute.coerceIn(0, 1440 - 15)
        val newEnd = (clampedStart + clampedDuration).coerceAtMost(1440)
        val newStart = if (newEnd - clampedStart < clampedDuration) {
            (newEnd - clampedDuration).coerceAtLeast(0)
        } else {
            clampedStart
        }
        return newStart to newEnd
    }

    /**
     * Resolves an active (non-canceled) occurrence date for [block] starting from the current
     * week of [today], searching up to [maxWeeks] before returning `null`.
     */
    fun findActiveOccurrenceDateForBlock(
        block: ScheduleBlock,
        overrides: List<ScheduleOverride>,
        today: LocalDate,
        maxWeeks: Int = 52
    ): LocalDate? {
        if (!block.isRecurring) {
            return block.specificDate
        }
        val dayOfWeek = block.dayOfWeek ?: return null
        if (dayOfWeek !in 1..7) return null
        val safeMaxWeeks = maxWeeks.coerceAtLeast(1)
        val canceledDates = overrides
            .asSequence()
            .filter { it.blockId == block.id && it.isCanceled }
            .map { it.occurrenceDate }
            .toSet()

        val thisWeekStart = weekStartMonday(today)
        var candidate = thisWeekStart.plus(dayOfWeek - 1, DateTimeUnit.DAY)
        repeat(safeMaxWeeks) {
            if (candidate !in canceledDates) {
                return candidate
            }
            candidate = candidate.plus(7, DateTimeUnit.DAY)
        }
        return null
    }

    /**
     * Expands all recurring and one-off [blocks] across [startDate]..[endDate] inclusive,
     * applying per-date [overrides] including cross-date moves and cancellations.
     */
    fun expandRange(
        blocks: List<ScheduleBlock>,
        overrides: List<ScheduleOverride>,
        subjectsById: Map<String, Subject>,
        startDate: LocalDate,
        endDate: LocalDate,
        includeCanceled: Boolean = false
    ): List<ScheduleInstance> {
        if (endDate < startDate) return emptyList()

        val overridesByBlockAndDate = overrides.associateBy { it.blockId to it.occurrenceDate }
        val blocksById = blocks.associateBy { it.id }
        val results = mutableListOf<ScheduleInstance>()
        val seenKeys = HashSet<Pair<String, LocalDate>>()

        // 1. Expand recurring blocks for every date in [startDate, endDate]
        // and one-off blocks whose specificDate is inside [startDate, endDate].
        var cursor = startDate
        while (cursor <= endDate) {
            val day = isoDayOfWeek(cursor)
            for (block in blocks) {
                val subject = block.subjectId?.let { subjectsById[it] }
                if (block.isRecurring) {
                    if (block.dayOfWeek == day) {
                        val ov = overridesByBlockAndDate[block.id to cursor]
                        val instance = resolveInstance(block, subject, cursor, ov)
                        seenKeys += block.id to cursor
                        if ((instance.effectiveDate in startDate..endDate && (includeCanceled || !instance.isCanceled)) ||
                            (includeCanceled && instance.isCanceled)
                        ) {
                            results += instance
                        }
                    }
                } else if (block.specificDate == cursor) {
                    val instance = resolveInstance(block, subject, cursor, override = null)
                    seenKeys += block.id to cursor
                    results += instance
                }
            }
            cursor = cursor.plus(1, DateTimeUnit.DAY)
        }

        // 2. Include recurring occurrences whose original date fell outside [startDate, endDate]
        //    but were moved into [startDate, endDate] via overrideDate.
        for (ov in overrides) {
            val targetDate = ov.overrideDate ?: continue
            if (targetDate !in startDate..endDate) continue
            val key = ov.blockId to ov.occurrenceDate
            if (!seenKeys.add(key)) continue
            val block = blocksById[ov.blockId] ?: continue
            if (!block.isRecurring) continue
            if (isoDayOfWeek(ov.occurrenceDate) != block.dayOfWeek) continue
            val subject = block.subjectId?.let { subjectsById[it] }
            val instance = resolveInstance(block, subject, ov.occurrenceDate, ov)
            if (includeCanceled || !instance.isCanceled) {
                results += instance
            }
        }

        return results.sortedWith(
            compareBy<ScheduleInstance>(
                { it.effectiveDate },
                { it.startMinute },
                { it.endMinute },
                { it.title.lowercase() }
            )
        )
    }

    /**
     * Returns canceled recurring occurrences whose original or override date lies in [startDate]..[endDate].
     */
    fun canceledOccurrencesInRange(
        blocks: List<ScheduleBlock>,
        overrides: List<ScheduleOverride>,
        subjectsById: Map<String, Subject>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<ScheduleInstance> {
        return expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = startDate,
            endDate = endDate,
            includeCanceled = true
        ).filter { it.isCanceled }
    }

    /**
     * Returns all active [existingInstances] on [candidateDate] strictly overlapping [startMinute]..[endMinute].
     * Back-to-back sessions (endA == startB) do NOT overlap.
     */
    fun findOverlaps(
        candidateDate: LocalDate,
        startMinute: Int,
        endMinute: Int,
        existingInstances: List<ScheduleInstance>,
        ignoreBlockId: String? = null,
        ignoreOriginalDate: LocalDate? = null
    ): List<ScheduleInstance> {
        return existingInstances.filter { existing ->
            if (existing.isCanceled) return@filter false
            if (existing.effectiveDate != candidateDate) return@filter false
            val isSameOccurrence = ignoreBlockId != null &&
                existing.blockId == ignoreBlockId &&
                (ignoreOriginalDate == null || existing.originalOccurrenceDate == ignoreOriginalDate)
            if (isSameOccurrence) return@filter false
            startMinute < existing.endMinute && existing.startMinute < endMinute
        }
    }

    /**
     * Finds other recurring [ScheduleBlock]s on [dayOfWeek] whose times strictly overlap.
     */
    fun findRecurringOverlaps(
        dayOfWeek: Int,
        startMinute: Int,
        endMinute: Int,
        blocks: List<ScheduleBlock>,
        ignoreBlockId: String? = null
    ): List<ScheduleBlock> {
        return blocks.filter { block ->
            block.isRecurring &&
                block.id != ignoreBlockId &&
                block.dayOfWeek == dayOfWeek &&
                startMinute < block.endMinute &&
                block.startMinute < endMinute
        }
    }

    /**
     * Assigns side-by-side columns to overlapping instances within a single day.
     */
    fun computeColumnLayout(dayInstances: List<ScheduleInstance>): List<PositionedScheduleInstance> {
        if (dayInstances.isEmpty()) return emptyList()
        val sorted = dayInstances.sortedWith(
            compareBy<ScheduleInstance>({ it.startMinute }, { it.endMinute }, { it.title.lowercase() })
        )

        // Partition into connected overlap clusters so non-overlapping groups stay full-width.
        val clusters = mutableListOf<MutableList<ScheduleInstance>>()
        var currentCluster = mutableListOf<ScheduleInstance>()
        var clusterMaxEnd = -1

        for (item in sorted) {
            if (currentCluster.isEmpty() || item.startMinute < clusterMaxEnd) {
                currentCluster += item
                clusterMaxEnd = maxOf(clusterMaxEnd, item.endMinute)
            } else {
                clusters += currentCluster
                currentCluster = mutableListOf(item)
                clusterMaxEnd = item.endMinute
            }
        }
        if (currentCluster.isNotEmpty()) {
            clusters += currentCluster
        }

        val positioned = mutableListOf<PositionedScheduleInstance>()
        for (cluster in clusters) {
            val columnEndMinutes = mutableListOf<Int>()
            val assignedColumns = IntArray(cluster.size)
            for (i in cluster.indices) {
                val item = cluster[i]
                var placedColumn = -1
                for (col in columnEndMinutes.indices) {
                    if (columnEndMinutes[col] <= item.startMinute) {
                        placedColumn = col
                        columnEndMinutes[col] = item.endMinute
                        break
                    }
                }
                if (placedColumn == -1) {
                    placedColumn = columnEndMinutes.size
                    columnEndMinutes += item.endMinute
                }
                assignedColumns[i] = placedColumn
            }
            val totalCols = columnEndMinutes.size.coerceAtLeast(1)
            for (i in cluster.indices) {
                positioned += PositionedScheduleInstance(
                    instance = cluster[i],
                    columnIndex = assignedColumns[i],
                    totalColumns = totalCols
                )
            }
        }
        return positioned
    }

    private fun resolveInstance(
        block: ScheduleBlock,
        subject: Subject?,
        occurrenceDate: LocalDate,
        override: ScheduleOverride?
    ): ScheduleInstance {
        val effectiveDate = override?.overrideDate ?: occurrenceDate
        return ScheduleInstance(
            blockId = block.id,
            subjectId = block.subjectId,
            subjectCode = subject?.code,
            originalOccurrenceDate = occurrenceDate,
            effectiveDate = effectiveDate,
            title = override?.overrideTitle ?: block.title,
            location = override?.overrideLocation ?: block.location,
            startMinute = override?.overrideStartMinute ?: block.startMinute,
            endMinute = override?.overrideEndMinute ?: block.endMinute,
            colorHex = subject?.colorHex ?: block.colorHex,
            isRecurring = block.isRecurring,
            isOverridden = override != null,
            isCanceled = override?.isCanceled == true,
            reminderMinutesBefore = block.reminderMinutesBefore,
            reminderMuted = block.reminderMuted
        )
    }
}
