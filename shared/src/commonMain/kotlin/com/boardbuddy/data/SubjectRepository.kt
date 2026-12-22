package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.model.SubjectValidator
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Persistence contract for managing academic subjects and reading their summary counts.
 */
interface SubjectRepository {
    fun observeSubjectsWithStats(): Flow<List<SubjectWithStats>>
    suspend fun getSubjectById(id: String): Subject?
    suspend fun createSubject(draft: SubjectDraft): Subject
    suspend fun updateSubject(id: String, draft: SubjectDraft): Subject?
    suspend fun deleteSubject(id: String): Boolean
}

/**
 * SQLDelight-backed [SubjectRepository] shared across Desktop and future Android targets.
 */
class SqlDelightSubjectRepository(
    private val database: BoardBuddyDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = PlatformUtil::generateUuid,
    private val clockProvider: () -> Long = PlatformUtil::currentTimeMillis,
    private val writeMutex: Mutex = Mutex()
) : SubjectRepository {

    private val queries = database.boardBuddyQueries

    override fun observeSubjectsWithStats(): Flow<List<SubjectWithStats>> {
        return queries.selectAllSubjectsWithStats()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.map { row ->
                    SubjectWithStats(
                        subject = Subject(
                            id = row.id,
                            code = row.code,
                            name = row.name,
                            instructor = row.instructor,
                            room = row.room,
                            colorHex = row.color_hex,
                            description = row.description,
                            createdAt = row.created_at,
                            updatedAt = row.updated_at
                        ),
                        scheduleCount = row.schedule_count.toInt(),
                        openAssignmentCount = row.open_assignment_count.toInt(),
                        noteCount = row.note_count.toInt()
                    )
                }
            }
    }

    override suspend fun getSubjectById(id: String): Subject? = withContext(ioDispatcher) {
        queries.selectSubjectById(id).executeAsOneOrNull()?.let { row ->
            Subject(
                id = row.id,
                code = row.code,
                name = row.name,
                instructor = row.instructor,
                room = row.room,
                colorHex = row.color_hex,
                description = row.description,
                createdAt = row.created_at,
                updatedAt = row.updated_at
            )
        }
    }

    override suspend fun createSubject(draft: SubjectDraft): Subject = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = SubjectValidator.validate(normalized)
        require(validation.isValid) { "Invalid subject draft: $validation" }

        val now = clockProvider()
        val subject = Subject(
            id = idProvider(),
            code = normalized.code,
            name = normalized.name,
            instructor = normalized.instructor,
            room = normalized.room,
            colorHex = normalized.colorHex,
            description = normalized.description,
            createdAt = now,
            updatedAt = now
        )
        writeMutex.withLock {
            queries.insertSubject(
                id = subject.id,
                code = subject.code,
                name = subject.name,
                instructor = subject.instructor,
                room = subject.room,
                color_hex = subject.colorHex,
                description = subject.description,
                created_at = subject.createdAt,
                updated_at = subject.updatedAt
            )
        }
        subject
    }

    override suspend fun updateSubject(id: String, draft: SubjectDraft): Subject? = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = SubjectValidator.validate(normalized)
        require(validation.isValid) { "Invalid subject draft: $validation" }

        writeMutex.withLock {
            database.transactionWithResult {
                val existing = queries.selectSubjectById(id).executeAsOneOrNull()
                    ?: return@transactionWithResult null
                val updatedAt = clockProvider()

                queries.updateSubject(
                    code = normalized.code,
                    name = normalized.name,
                    instructor = normalized.instructor,
                    room = normalized.room,
                    color_hex = normalized.colorHex,
                    description = normalized.description,
                    updated_at = updatedAt,
                    id = id
                )

                Subject(
                    id = existing.id,
                    code = normalized.code,
                    name = normalized.name,
                    instructor = normalized.instructor,
                    room = normalized.room,
                    colorHex = normalized.colorHex,
                    description = normalized.description,
                    createdAt = existing.created_at,
                    updatedAt = updatedAt
                )
            }
        }
    }

    override suspend fun deleteSubject(id: String): Boolean = withContext(ioDispatcher) {
        writeMutex.withLock {
            database.transactionWithResult {
                val exists = queries.selectSubjectById(id).executeAsOneOrNull() != null
                if (exists) {
                    queries.deleteSubjectById(id)
                }
                exists
            }
        }
    }
}
