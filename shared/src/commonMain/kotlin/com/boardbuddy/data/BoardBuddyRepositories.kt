package com.boardbuddy.data

import androidx.compose.runtime.Stable
import com.boardbuddy.db.BoardBuddyDatabase
import kotlinx.coroutines.sync.Mutex

/**
 * Bundles the offline repositories sharing a single [BoardBuddyDatabase] and serialized write [Mutex].
 */
@Stable
data class BoardBuddyRepositories(
    val subjects: SubjectRepository,
    val schedule: ScheduleRepository,
    val assignments: AssignmentRepository,
    val notes: NoteRepository,
    val attachments: AttachmentRepository,
    val settings: SettingsRepository
) {
    companion object {
        fun fromDatabase(
            database: BoardBuddyDatabase,
            attachmentsDir: String,
            writeMutex: Mutex
        ): BoardBuddyRepositories = BoardBuddyRepositories(
            subjects = SqlDelightSubjectRepository(database, writeMutex = writeMutex),
            schedule = SqlDelightScheduleRepository(database, writeMutex = writeMutex),
            assignments = SqlDelightAssignmentRepository(database, writeMutex = writeMutex),
            notes = SqlDelightNoteRepository(database, writeMutex = writeMutex),
            attachments = SqlDelightAttachmentRepository(
                database = database,
                attachmentsDir = attachmentsDir,
                writeMutex = writeMutex
            ),
            settings = SqlDelightSettingsRepository(database, writeMutex = writeMutex)
        )
    }
}
