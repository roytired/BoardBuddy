package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.db.Note as DbNote
import com.boardbuddy.model.Note
import com.boardbuddy.model.NoteDraft
import com.boardbuddy.model.NoteValidator
import com.boardbuddy.platform.PlatformUtil
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Persistence contract for Markdown notes (standalone, subject-linked, or item-attached).
 */
interface NoteRepository {
    fun observeAllNotes(): Flow<List<Note>>
    suspend fun getNoteById(id: String): Note?
    suspend fun createNote(draft: NoteDraft): Note
    suspend fun updateNote(id: String, draft: NoteDraft): Note?
    suspend fun deleteNote(id: String): Boolean
}

/**
 * SQLDelight-backed [NoteRepository] shared across Desktop and Phase 2 Android targets.
 */
class SqlDelightNoteRepository(
    private val database: BoardBuddyDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = PlatformUtil::generateUuid,
    private val clockProvider: () -> Long = PlatformUtil::currentTimeMillis,
    private val writeMutex: Mutex = Mutex()
) : NoteRepository {

    private val queries = database.boardBuddyQueries

    override fun observeAllNotes(): Flow<List<Note>> {
        return queries.selectAllNotes()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map(::mapNote) }
    }

    override suspend fun getNoteById(id: String): Note? = withContext(ioDispatcher) {
        queries.selectNoteById(id).executeAsOneOrNull()?.let(::mapNote)
    }

    override suspend fun createNote(draft: NoteDraft): Note = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = NoteValidator.validate(normalized)
        require(validation.isValid) { "Invalid note draft: $validation" }

        val now = clockProvider()
        val note = Note(
            id = idProvider(),
            title = normalized.title,
            contentMarkdown = normalized.contentMarkdown,
            subjectId = normalized.subjectId,
            scheduleBlockId = normalized.scheduleBlockId,
            assignmentId = normalized.assignmentId,
            createdAt = now,
            updatedAt = now
        )

        writeMutex.withLock {
            queries.insertNote(
                id = note.id,
                title = note.title,
                content_markdown = note.contentMarkdown,
                subject_id = note.subjectId,
                schedule_block_id = note.scheduleBlockId,
                assignment_id = note.assignmentId,
                created_at = note.createdAt,
                updated_at = note.updatedAt
            )
        }
        note
    }

    override suspend fun updateNote(id: String, draft: NoteDraft): Note? = withContext(ioDispatcher) {
        val normalized = draft.normalized()
        val validation = NoteValidator.validate(normalized)
        require(validation.isValid) { "Invalid note draft: $validation" }

        writeMutex.withLock {
            database.transactionWithResult {
                val existing = queries.selectNoteById(id).executeAsOneOrNull()
                    ?: return@transactionWithResult null
                val updatedAt = clockProvider()

                queries.updateNote(
                    title = normalized.title,
                    content_markdown = normalized.contentMarkdown,
                    subject_id = normalized.subjectId,
                    schedule_block_id = normalized.scheduleBlockId,
                    assignment_id = normalized.assignmentId,
                    updated_at = updatedAt,
                    id = id
                )

                Note(
                    id = existing.id,
                    title = normalized.title,
                    contentMarkdown = normalized.contentMarkdown,
                    subjectId = normalized.subjectId,
                    scheduleBlockId = normalized.scheduleBlockId,
                    assignmentId = normalized.assignmentId,
                    createdAt = existing.created_at,
                    updatedAt = updatedAt
                )
            }
        }
    }

    override suspend fun deleteNote(id: String): Boolean = withContext(ioDispatcher) {
        writeMutex.withLock {
            database.transactionWithResult {
                val exists = queries.selectNoteById(id).executeAsOneOrNull() != null
                if (exists) {
                    queries.deleteNoteById(id)
                }
                exists
            }
        }
    }

    private fun mapNote(row: DbNote): Note = Note(
        id = row.id,
        title = row.title,
        contentMarkdown = row.content_markdown,
        subjectId = row.subject_id,
        scheduleBlockId = row.schedule_block_id,
        assignmentId = row.assignment_id,
        createdAt = row.created_at,
        updatedAt = row.updated_at
    )
}
