package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.db.Schedule_block
import com.boardbuddy.db.Schedule_override
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleBlockDraft
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.ScheduleOverrideDraft
import com.boardbuddy.model.ScheduleValidator
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/**
 * Persistence contract for recurring/one-off schedule blocks and per-date overrides.
 */
interface ScheduleRepository {
    fun observeAllBlocks(): Flow<List<ScheduleBlock>>
    fun observeAllOverrides(): Flow<List<ScheduleOverride>>
    fun observeBlocksForSubject(subjectId: String): Flow<List<ScheduleBlock>>
    suspend fun getBlockById(id: String): ScheduleBlock?
    suspend fun createBlock(draft: ScheduleBlockDraft): ScheduleBlock
    suspend fun updateBlock(id: String, draft: ScheduleBlockDraft): ScheduleBlock?
    suspend fun deleteBlock(id: String): Boolean
    suspend fun saveOccurrenceOverride(
        blockId: String,
        occurrenceDate: LocalDate,
        draft: ScheduleOverrideDraft
    ): ScheduleOverride
    suspend fun cancelOccurrence(blockId: String, occurrenceDate: LocalDate): ScheduleOverride
    suspend fun restoreOccurrence(blockId: String, occurrenceDate: LocalDate): Boolean
}

/**
 * SQLDelight-backed [ScheduleRepository] shared across Desktop and future Android targets.
 */
class SqlDelightScheduleRepository(
    private val database: BoardBuddyDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = PlatformUtil::generateUuid,
    private val clockProvider: () -> Long = PlatformUtil::currentTimeMillis,
    private val writeMutex: Mutex = Mutex()
) : ScheduleRepository {

    private val queries = database.boardBuddyQueries

    override fun observeAllBlocks(): Flow<List<ScheduleBlock>> {
        return queries.selectAllScheduleBlocks()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapBlock) }
    }

    override fun observeAllOverrides(): Flow<List<ScheduleOverride>> {
        return queries.selectAllScheduleOverrides()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapOverride) }
    }

    override fun observeBlocksForSubject(subjectId: String): Flow<List<ScheduleBlock>> {
        return queries.selectScheduleBlocksBySubject(subjectId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapBlock) }
    }

    override suspend fun getBlockById(id: String): ScheduleBlock? = withContext(ioDispatcher) {
        queries.selectScheduleBlockById(id).executeAsOneOrNull()?.let(::mapBlock)
    }

    override suspend fun createBlock(draft: ScheduleBlockDraft): ScheduleBlock = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = ScheduleValidator.validateBlock(normalized)
        require(validation.isValid) { "Invalid schedule block draft: $validation" }

        val now = clockProvider()
        val block = ScheduleBlock(
            id = idProvider(),
            subjectId = normalized.subjectId,
            title = normalized.title,
            location = normalized.location,
            isRecurring = normalized.isRecurring,
            dayOfWeek = normalized.dayOfWeek,
            specificDate = normalized.specificDate,
            startMinute = normalized.startMinute,
            endMinute = normalized.endMinute,
            colorHex = normalized.colorHex,
            reminderMinutesBefore = normalized.reminderMinutesBefore,
            reminderMuted = normalized.reminderMuted,
            createdAt = now,
            updatedAt = now
        )

        writeMutex.withLock {
            queries.insertScheduleBlock(
                id = block.id,
                subject_id = block.subjectId,
                title = block.title,
                location = block.location,
                day_of_week = block.dayOfWeek?.toLong(),
                specific_date = block.specificDate?.toString(),
                start_minute = block.startMinute.toLong(),
                end_minute = block.endMinute.toLong(),
                is_recurring = if (block.isRecurring) 1L else 0L,
                color_hex = block.colorHex,
                reminder_minutes_before = block.reminderMinutesBefore?.toLong(),
                reminder_muted = if (block.reminderMuted) 1L else 0L,
                created_at = block.createdAt,
                updated_at = block.updatedAt
            )
        }
        block
    }

    override suspend fun updateBlock(id: String, draft: ScheduleBlockDraft): ScheduleBlock? = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = ScheduleValidator.validateBlock(normalized)
        require(validation.isValid) { "Invalid schedule block draft: $validation" }

        writeMutex.withLock {
            val existing = queries.selectScheduleBlockById(id).executeAsOneOrNull() ?: return@withLock null
            val updatedAt = clockProvider()
            val wasRecurring = existing.is_recurring != 0L
            val existingDayOfWeek = existing.day_of_week?.toInt()
            val shouldClearOverrides =
                (wasRecurring && !normalized.isRecurring) ||
                    (wasRecurring && normalized.isRecurring && existingDayOfWeek != normalized.dayOfWeek)

            database.transaction {
                queries.updateScheduleBlock(
                    subject_id = normalized.subjectId,
                    title = normalized.title,
                    location = normalized.location,
                    day_of_week = normalized.dayOfWeek?.toLong(),
                    specific_date = normalized.specificDate?.toString(),
                    start_minute = normalized.startMinute.toLong(),
                    end_minute = normalized.endMinute.toLong(),
                    is_recurring = if (normalized.isRecurring) 1L else 0L,
                    color_hex = normalized.colorHex,
                    reminder_minutes_before = normalized.reminderMinutesBefore?.toLong(),
                    reminder_muted = if (normalized.reminderMuted) 1L else 0L,
                    updated_at = updatedAt,
                    id = id
                )
                if (shouldClearOverrides) {
                    queries.deleteScheduleOverridesForBlock(id)
                }
            }

            ScheduleBlock(
                id = existing.id,
                subjectId = normalized.subjectId,
                title = normalized.title,
                location = normalized.location,
                isRecurring = normalized.isRecurring,
                dayOfWeek = normalized.dayOfWeek,
                specificDate = normalized.specificDate,
                startMinute = normalized.startMinute,
                endMinute = normalized.endMinute,
                colorHex = normalized.colorHex,
                reminderMinutesBefore = normalized.reminderMinutesBefore,
                reminderMuted = normalized.reminderMuted,
                createdAt = existing.created_at,
                updatedAt = updatedAt
            )
        }
    }

    override suspend fun deleteBlock(id: String): Boolean = withContext(ioDispatcher) {
        writeMutex.withLock {
            database.transactionWithResult {
                val exists = queries.selectScheduleBlockById(id).executeAsOneOrNull() != null
                if (exists) {
                    queries.deleteScheduleBlockById(id)
                }
                exists
            }
        }
    }

    override suspend fun saveOccurrenceOverride(
        blockId: String,
        occurrenceDate: LocalDate,
        draft: ScheduleOverrideDraft
    ): ScheduleOverride = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = ScheduleValidator.validateOverride(normalized)
        require(validation.isValid) { "Invalid schedule override draft: $validation" }

        val occurrenceText = occurrenceDate.toString()
        writeMutex.withLock {
            database.transactionWithResult {
                val existing = queries.selectOverrideForBlockAndDate(blockId, occurrenceText).executeAsOneOrNull()
                val now = clockProvider()
                val id = existing?.id ?: idProvider()
                val createdAt = existing?.created_at ?: now

                queries.upsertScheduleOverride(
                    id = id,
                    block_id = blockId,
                    occurrence_date = occurrenceText,
                    is_canceled = 0L,
                    override_date = normalized.overrideDate.toString(),
                    override_title = normalized.title,
                    override_location = normalized.location,
                    override_start_minute = normalized.startMinute.toLong(),
                    override_end_minute = normalized.endMinute.toLong(),
                    created_at = createdAt,
                    updated_at = now
                )

                ScheduleOverride(
                    id = id,
                    blockId = blockId,
                    occurrenceDate = occurrenceDate,
                    isCanceled = false,
                    overrideDate = normalized.overrideDate,
                    overrideTitle = normalized.title,
                    overrideLocation = normalized.location,
                    overrideStartMinute = normalized.startMinute,
                    overrideEndMinute = normalized.endMinute,
                    createdAt = createdAt,
                    updatedAt = now
                )
            }
        }
    }

    override suspend fun cancelOccurrence(
        blockId: String,
        occurrenceDate: LocalDate
    ): ScheduleOverride = withContext(ioDispatcher) {
        val occurrenceText = occurrenceDate.toString()
        writeMutex.withLock {
            database.transactionWithResult {
                val existing = queries.selectOverrideForBlockAndDate(blockId, occurrenceText).executeAsOneOrNull()
                val now = clockProvider()
                val id = existing?.id ?: idProvider()
                val createdAt = existing?.created_at ?: now

                queries.upsertScheduleOverride(
                    id = id,
                    block_id = blockId,
                    occurrence_date = occurrenceText,
                    is_canceled = 1L,
                    override_date = existing?.override_date,
                    override_title = existing?.override_title,
                    override_location = existing?.override_location,
                    override_start_minute = existing?.override_start_minute,
                    override_end_minute = existing?.override_end_minute,
                    created_at = createdAt,
                    updated_at = now
                )

                ScheduleOverride(
                    id = id,
                    blockId = blockId,
                    occurrenceDate = occurrenceDate,
                    isCanceled = true,
                    overrideDate = existing?.override_date?.let(LocalDate::parse),
                    overrideTitle = existing?.override_title,
                    overrideLocation = existing?.override_location,
                    overrideStartMinute = existing?.override_start_minute?.toInt(),
                    overrideEndMinute = existing?.override_end_minute?.toInt(),
                    createdAt = createdAt,
                    updatedAt = now
                )
            }
        }
    }

    override suspend fun restoreOccurrence(
        blockId: String,
        occurrenceDate: LocalDate
    ): Boolean = withContext(ioDispatcher) {
        val occurrenceText = occurrenceDate.toString()
        writeMutex.withLock {
            database.transactionWithResult {
                val exists = queries.selectOverrideForBlockAndDate(blockId, occurrenceText).executeAsOneOrNull() != null
                if (exists) {
                    queries.deleteScheduleOverride(blockId, occurrenceText)
                }
                exists
            }
        }
    }

    private fun mapBlock(row: Schedule_block): ScheduleBlock = ScheduleBlock(
        id = row.id,
        subjectId = row.subject_id,
        title = row.title,
        location = row.location,
        isRecurring = row.is_recurring != 0L,
        dayOfWeek = row.day_of_week?.toInt(),
        specificDate = row.specific_date?.let(LocalDate::parse),
        startMinute = row.start_minute.toInt(),
        endMinute = row.end_minute.toInt(),
        colorHex = row.color_hex,
        reminderMinutesBefore = row.reminder_minutes_before?.toInt(),
        reminderMuted = row.reminder_muted != 0L,
        createdAt = row.created_at,
        updatedAt = row.updated_at
    )

    private fun mapOverride(row: Schedule_override): ScheduleOverride = ScheduleOverride(
        id = row.id,
        blockId = row.block_id,
        occurrenceDate = LocalDate.parse(row.occurrence_date),
        isCanceled = row.is_canceled != 0L,
        overrideDate = row.override_date?.let(LocalDate::parse),
        overrideTitle = row.override_title,
        overrideLocation = row.override_location,
        overrideStartMinute = row.override_start_minute?.toInt(),
        overrideEndMinute = row.override_end_minute?.toInt(),
        createdAt = row.created_at,
        updatedAt = row.updated_at
    )
}
