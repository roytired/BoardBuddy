package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.Assignment as DbAssignment
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentDraft
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.AssignmentValidator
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
 * Persistence contract for academic assignments and deadlines.
 */
interface AssignmentRepository {
    fun observeAllAssignments(): Flow<List<Assignment>>
    fun observeAssignmentsForSubject(subjectId: String): Flow<List<Assignment>>
    suspend fun getAssignmentById(id: String): Assignment?
    suspend fun createAssignment(draft: AssignmentDraft): Assignment
    suspend fun updateAssignment(id: String, draft: AssignmentDraft): Assignment?
    suspend fun updateAssignmentStatus(id: String, status: AssignmentStatus): Assignment?
    suspend fun deleteAssignment(id: String): Boolean
}

/**
 * SQLDelight-backed [AssignmentRepository] shared across Desktop and Phase 2 Android targets.
 */
class SqlDelightAssignmentRepository(
    private val database: BoardBuddyDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = PlatformUtil::generateUuid,
    private val clockProvider: () -> Long = PlatformUtil::currentTimeMillis,
    private val writeMutex: Mutex = Mutex()
) : AssignmentRepository {

    private val queries = database.boardBuddyQueries

    override fun observeAllAssignments(): Flow<List<Assignment>> {
        return queries.selectAllAssignments()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapAssignment) }
    }

    override fun observeAssignmentsForSubject(subjectId: String): Flow<List<Assignment>> {
        return queries.selectAssignmentsBySubject(subjectId)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapAssignment) }
    }

    override suspend fun getAssignmentById(id: String): Assignment? = withContext(ioDispatcher) {
        queries.selectAssignmentById(id).executeAsOneOrNull()?.let(::mapAssignment)
    }

    override suspend fun createAssignment(draft: AssignmentDraft): Assignment = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = AssignmentValidator.validate(normalized)
        require(validation.isValid) { "Invalid assignment draft: $validation" }

        val now = clockProvider()
        val completedAt = if (normalized.status == AssignmentStatus.DONE) now else null
        val dueDate = normalized.dueDate ?: error("dueDate validated non-null")
        val offsetsCsv = AssignmentEngine.formatReminderOffsetsCsv(normalized.reminderOffsetsMinutes)

        val assignment = Assignment(
            id = idProvider(),
            subjectId = normalized.subjectId,
            title = normalized.title,
            description = normalized.description,
            dueDate = dueDate,
            dueMinute = normalized.dueMinute,
            status = normalized.status,
            priority = normalized.priority,
            reminderOffsetsMinutes = AssignmentEngine.parseReminderOffsetsCsv(offsetsCsv),
            reminderMuted = normalized.reminderMuted,
            completedAt = completedAt,
            createdAt = now,
            updatedAt = now
        )

        writeMutex.withLock {
            queries.insertAssignment(
                id = assignment.id,
                subject_id = assignment.subjectId,
                title = assignment.title,
                description = assignment.description,
                due_date = assignment.dueDate.toString(),
                due_minute = assignment.dueMinute.toLong(),
                status = assignment.status.dbValue,
                priority = assignment.priority.dbValue,
                reminder_offsets_csv = offsetsCsv,
                reminder_muted = if (assignment.reminderMuted) 1L else 0L,
                completed_at = assignment.completedAt,
                created_at = assignment.createdAt,
                updated_at = assignment.updatedAt
            )
        }

        assignment
    }

    override suspend fun updateAssignment(id: String, draft: AssignmentDraft): Assignment? = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = AssignmentValidator.validate(normalized)
        require(validation.isValid) { "Invalid assignment draft: $validation" }

        writeMutex.withLock {
            database.transactionWithResult {
                val existing = queries.selectAssignmentById(id).executeAsOneOrNull()
                    ?: return@transactionWithResult null
                val now = clockProvider()
                val dueDate = normalized.dueDate ?: error("dueDate validated non-null")
                val completedAt = when (normalized.status) {
                    AssignmentStatus.DONE -> existing.completed_at ?: now
                    AssignmentStatus.TODO, AssignmentStatus.IN_PROGRESS -> null
                }
                val offsetsCsv = AssignmentEngine.formatReminderOffsetsCsv(normalized.reminderOffsetsMinutes)

                queries.updateAssignment(
                    subject_id = normalized.subjectId,
                    title = normalized.title,
                    description = normalized.description,
                    due_date = dueDate.toString(),
                    due_minute = normalized.dueMinute.toLong(),
                    status = normalized.status.dbValue,
                    priority = normalized.priority.dbValue,
                    reminder_offsets_csv = offsetsCsv,
                    reminder_muted = if (normalized.reminderMuted) 1L else 0L,
                    completed_at = completedAt,
                    updated_at = now,
                    id = id
                )

                Assignment(
                    id = existing.id,
                    subjectId = normalized.subjectId,
                    title = normalized.title,
                    description = normalized.description,
                    dueDate = dueDate,
                    dueMinute = normalized.dueMinute,
                    status = normalized.status,
                    priority = normalized.priority,
                    reminderOffsetsMinutes = AssignmentEngine.parseReminderOffsetsCsv(offsetsCsv),
                    reminderMuted = normalized.reminderMuted,
                    completedAt = completedAt,
                    createdAt = existing.created_at,
                    updatedAt = now
                )
            }
        }
    }

    override suspend fun updateAssignmentStatus(id: String, status: AssignmentStatus): Assignment? =
        withContext(ioDispatcher) {
            writeMutex.withLock {
                database.transactionWithResult {
                    val existing = queries.selectAssignmentById(id).executeAsOneOrNull()
                        ?: return@transactionWithResult null
                    val now = clockProvider()
                    val completedAt = when (status) {
                        AssignmentStatus.DONE -> existing.completed_at ?: now
                        AssignmentStatus.TODO, AssignmentStatus.IN_PROGRESS -> null
                    }
                    queries.updateAssignmentStatus(
                        status = status.dbValue,
                        completed_at = completedAt,
                        updated_at = now,
                        id = id
                    )
                    mapAssignment(existing).copy(
                        status = status,
                        completedAt = completedAt,
                        updatedAt = now
                    )
                }
            }
        }

    override suspend fun deleteAssignment(id: String): Boolean = withContext(ioDispatcher) {
        writeMutex.withLock {
            database.transactionWithResult {
                val exists = queries.selectAssignmentById(id).executeAsOneOrNull() != null
                if (exists) {
                    queries.deleteAssignmentById(id)
                }
                exists
            }
        }
    }

    private fun mapAssignment(row: DbAssignment): Assignment = Assignment(
        id = row.id,
        subjectId = row.subject_id,
        title = row.title,
        description = row.description,
        dueDate = LocalDate.parse(row.due_date),
        dueMinute = row.due_minute.toInt(),
        status = AssignmentStatus.fromDb(row.status),
        priority = AssignmentPriority.fromDb(row.priority),
        reminderOffsetsMinutes = AssignmentEngine.parseReminderOffsetsCsv(row.reminder_offsets_csv),
        reminderMuted = row.reminder_muted != 0L,
        completedAt = row.completed_at,
        createdAt = row.created_at,
        updatedAt = row.updated_at
    )
}
