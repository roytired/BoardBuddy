package com.boardbuddy.android

import app.cash.sqldelight.db.SqlDriver
import com.boardbuddy.data.AssignmentRepository
import com.boardbuddy.data.AttachmentRepository
import com.boardbuddy.data.BackupService
import com.boardbuddy.data.NoteRepository
import com.boardbuddy.data.ScheduleRepository
import com.boardbuddy.data.SettingsRepository
import com.boardbuddy.data.SqlDelightAssignmentRepository
import com.boardbuddy.data.SqlDelightAttachmentRepository
import com.boardbuddy.data.SqlDelightNoteRepository
import com.boardbuddy.data.SqlDelightScheduleRepository
import com.boardbuddy.data.SqlDelightSettingsRepository
import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.data.SubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.BoardBuddyDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Process-scoped holder for the active SQLite driver, serialized write mutex, repositories,
 * and backup export / Replace Restore lifecycle across Activity and background workers.
 */
class BoardBuddyAppContainer(
    private val onBackupRestored: () -> Unit = {}
) {

    data class DatabaseSession(
        val generation: Int,
        val driver: SqlDriver,
        val database: BoardBuddyDatabase,
        val writeMutex: Mutex,
        val subjectRepository: SubjectRepository,
        val scheduleRepository: ScheduleRepository,
        val assignmentRepository: AssignmentRepository,
        val noteRepository: NoteRepository,
        val attachmentRepository: AttachmentRepository,
        val settingsRepository: SettingsRepository
    )

    val reminderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lifecycleMutex = Mutex()
    private var nextGeneration = 1

    private val _session = MutableStateFlow<DatabaseSession?>(createSession(nextGeneration++))
    val session: StateFlow<DatabaseSession?> = _session.asStateFlow()

    private val _pendingPostRestoreMessage = MutableStateFlow<String?>(null)
    val pendingPostRestoreMessage: StateFlow<String?> = _pendingPostRestoreMessage.asStateFlow()

    private val _pendingDeepLink = MutableStateFlow<BoardBuddyDeepLink?>(null)
    val pendingDeepLink: StateFlow<BoardBuddyDeepLink?> = _pendingDeepLink.asStateFlow()

    private val _whiteboardState = MutableStateFlow(WhiteboardState())
    val whiteboardState: StateFlow<WhiteboardState> = _whiteboardState.asStateFlow()

    fun updateWhiteboardState(state: WhiteboardState) {
        _whiteboardState.value = state
    }

    @Volatile
    var lastKnownSettings: AppSettings = AppSettings()
        private set

    fun updateCachedSettings(settings: AppSettings) {
        lastKnownSettings = settings
    }

    fun consumePostRestoreMessage() {
        _pendingPostRestoreMessage.value = null
    }

    fun publishDeepLink(link: BoardBuddyDeepLink) {
        _pendingDeepLink.value = link
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }

    suspend fun exportBackup(outputZipPath: String): BackupExportResult = appScope.async {
        lifecycleMutex.withLock {
            val currentSession = _session.value
                ?: return@withLock BackupExportResult.Failure("Database is currently unavailable.")

            val result = currentSession.writeMutex.withLock {
                BackupService.exportBackup(
                    dbPath = AppPaths.databasePath(),
                    attachmentsDir = AppPaths.attachmentsDir,
                    outputZipPath = outputZipPath
                )
            }
            if (result is BackupExportResult.Success) {
                currentSession.settingsRepository.recordBackupTimestamp(PlatformUtil.currentTimeMillis())
            }
            result
        }
    }.await()

    suspend fun restoreBackup(zipPath: String): BackupRestoreResult = appScope.async {
        lifecycleMutex.withLock {
            var driverWasClosed = false
            val currentSession = _session.value
            val result = if (currentSession != null) {
                // Serialize against any in-flight DB writes (e.g. background ReminderWorker) during
                // pre-restore safety snapshot creation and active driver teardown.
                currentSession.writeMutex.withLock {
                    runRestoreSwap(zipPath) { driverWasClosed = true }
                }
            } else {
                runRestoreSwap(zipPath) { driverWasClosed = true }
            }

            withContext(NonCancellable + Dispatchers.Main.immediate) {
                when (result) {
                    is BackupRestoreResult.Success -> {
                        _pendingPostRestoreMessage.value =
                            "Backup restored cleanly (${result.restoredAttachmentCount} attachment(s))."
                        onBackupRestored()
                    }
                    is BackupRestoreResult.Failure -> {
                        if (driverWasClosed) {
                            _pendingPostRestoreMessage.value =
                                "Backup restore failed: ${result.reason}"
                        }
                    }
                }
            }
            result
        }
    }.await()

    private suspend fun runRestoreSwap(
        zipPath: String,
        onDriverClosed: () -> Unit
    ): BackupRestoreResult = BackupService.restoreBackup(
        zipPath = zipPath,
        dbPath = AppPaths.databasePath(),
        attachmentsDir = AppPaths.attachmentsDir,
        backupsDir = AppPaths.backupsDir,
        closeActiveDriver = {
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                onDriverClosed()
                val oldSession = _session.value
                _session.value = null
                delay(50L)
                oldSession?.driver?.close()
            }
        },
        reopenDriver = {
            val newSession = createSession(nextGeneration++)
            try {
                // AndroidSqliteDriver opens SQLite lazily; force open + schema migration now so any
                // failure triggers BackupArchiveHelper rollback before publishing the new session.
                newSession.database.boardBuddyQueries.selectAllSettings().executeAsList()
            } catch (t: Throwable) {
                runCatching { newSession.driver.close() }
                throw t
            }
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                _session.value = newSession
            }
        }
    )

    private fun createSession(generation: Int): DatabaseSession {
        AppPaths.ensureDirectories()
        val driver = DatabaseDriverFactory().createDriver(AppPaths.databasePath())
        val database = BoardBuddyDatabase(driver)
        val writeMutex = Mutex()
        return DatabaseSession(
            generation = generation,
            driver = driver,
            database = database,
            writeMutex = writeMutex,
            subjectRepository = SqlDelightSubjectRepository(database, writeMutex = writeMutex),
            scheduleRepository = SqlDelightScheduleRepository(database, writeMutex = writeMutex),
            assignmentRepository = SqlDelightAssignmentRepository(database, writeMutex = writeMutex),
            noteRepository = SqlDelightNoteRepository(database, writeMutex = writeMutex),
            attachmentRepository = SqlDelightAttachmentRepository(
                database = database,
                attachmentsDir = AppPaths.attachmentsDir,
                writeMutex = writeMutex
            ),
            settingsRepository = SqlDelightSettingsRepository(database, writeMutex = writeMutex)
        )
    }
}
