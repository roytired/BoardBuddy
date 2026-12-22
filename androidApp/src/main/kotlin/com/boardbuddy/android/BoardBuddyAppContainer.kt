package com.boardbuddy.android

import app.cash.sqldelight.db.SqlDriver
import com.boardbuddy.data.BackupService
import com.boardbuddy.data.BoardBuddyRepositories
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.AttachmentConstants
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.BoardBuddyDeepLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
        val repositories: BoardBuddyRepositories
    )

    val reminderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lifecycleMutex = Mutex()
    private var nextGeneration = 1

    private val _session = MutableStateFlow<DatabaseSession?>(createSession(nextGeneration++))
    val session: StateFlow<DatabaseSession?> = _session.asStateFlow()

    internal val safPickerCoordinator = SafPickerCoordinator()

    private val _pendingPostRestoreMessage = MutableStateFlow<String?>(null)
    val pendingPostRestoreMessage: StateFlow<String?> = _pendingPostRestoreMessage.asStateFlow()

    private val _pendingRestoreConfirmation = MutableStateFlow<Pair<String, String>?>(null)
    val pendingRestoreConfirmation: StateFlow<Pair<String, String>?> = _pendingRestoreConfirmation.asStateFlow()

    private val _pendingDeepLink = MutableStateFlow<BoardBuddyDeepLink?>(null)
    val pendingDeepLink: StateFlow<BoardBuddyDeepLink?> = _pendingDeepLink.asStateFlow()

    private val _whiteboardState = MutableStateFlow(WhiteboardState())
    val whiteboardState: StateFlow<WhiteboardState> = _whiteboardState.asStateFlow()

    fun updateWhiteboardState(transform: (WhiteboardState) -> WhiteboardState) {
        _whiteboardState.update(transform)
    }

    fun updateActiveAttachmentTarget(target: Pair<AttachmentTargetType, String>?) {
        safPickerCoordinator.setActiveAttachmentTarget(target)
    }

    fun consumePendingRestoreConfirmation() {
        _pendingRestoreConfirmation.value = null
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

    suspend fun exportBackup(outputZipPath: String): BackupExportResult {
        val deferred = appScope.async {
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
                    currentSession.repositories.settings.recordBackupTimestamp(PlatformUtil.currentTimeMillis())
                }
                result
            }
        }
        return try {
            deferred.await()
        } catch (ce: CancellationException) {
            // Caller Activity/composition was torn down mid-export; surface the completed outcome.
            appScope.launch {
                val result = runCatching { deferred.await() }.getOrElse { err ->
                    BackupExportResult.Failure(err.message ?: "Unexpected error")
                }
                val banner = formatExportResultBanner(result)
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    _pendingPostRestoreMessage.value = banner
                }
            }
            throw ce
        }
    }

    fun handleSafBackupExportResult(uriString: String?) {
        when (val dispatch = safPickerCoordinator.onBackupExportResult(uriString)) {
            is SafResultDispatch.Orphaned -> {
                val targetUri = dispatch.value ?: return
                appScope.launch {
                    val result = runCatching { exportBackup(targetUri) }.getOrElse { err ->
                        BackupExportResult.Failure(err.message ?: "Unexpected error")
                    }
                    val banner = formatExportResultBanner(result)
                    withContext(NonCancellable + Dispatchers.Main.immediate) {
                        _pendingPostRestoreMessage.value = banner
                    }
                }
            }
            SafResultDispatch.DeliveredToCaller, SafResultDispatch.Ignored -> Unit
        }
    }

    fun handleSafBackupImportResult(uriString: String?) {
        when (val dispatch = safPickerCoordinator.onBackupImportResult(uriString)) {
            is SafResultDispatch.Orphaned -> {
                val selectedUri = dispatch.value ?: return
                appScope.launch {
                    val displayName = if (selectedUri.startsWith("content://", ignoreCase = true)) {
                        runCatching { PlatformFiles.displayNameForPath(selectedUri) }
                            .getOrDefault(selectedUri)
                    } else {
                        selectedUri
                    }
                    withContext(NonCancellable + Dispatchers.Main.immediate) {
                        _pendingRestoreConfirmation.value = selectedUri to displayName
                    }
                }
            }
            SafResultDispatch.DeliveredToCaller, SafResultDispatch.Ignored -> Unit
        }
    }

    fun handleSafImportFilesResult(uris: List<String>) {
        when (val dispatch = safPickerCoordinator.onImportFilesResult(uris)) {
            is SafResultDispatch.Orphaned -> {
                val target = dispatch.attachmentTarget ?: return
                appScope.launch {
                    val currentSession = _session.value
                    val banner = if (currentSession == null) {
                        "Could not import files because storage is unavailable."
                    } else {
                        var imported = 0
                        var skipped = 0
                        var tooLarge = 0
                        var failed = 0
                        for (uri in dispatch.value) {
                            when (
                                val outcome = currentSession.repositories.attachments.importAndLinkFile(
                                    sourcePath = uri,
                                    targetType = target.first,
                                    targetId = target.second
                                )
                            ) {
                                is AttachmentImportOutcome.Success -> {
                                    if (outcome.deduplicated) skipped++ else imported++
                                }
                                is AttachmentImportOutcome.TooLarge -> tooLarge++
                                is AttachmentImportOutcome.Failure -> failed++
                            }
                        }
                        buildString {
                            append("Attached ${imported + skipped} file(s)")
                            if (tooLarge > 0) append(", $tooLarge exceeded limit")
                            if (failed > 0) append(", $failed failed")
                        }
                    }
                    withContext(NonCancellable + Dispatchers.Main.immediate) {
                        _pendingPostRestoreMessage.value = banner
                    }
                }
            }
            SafResultDispatch.DeliveredToCaller, SafResultDispatch.Ignored -> Unit
        }
    }

    private fun formatExportResultBanner(result: BackupExportResult): String = when (result) {
        is BackupExportResult.Success -> {
            val displayTarget = if (result.outputPath.startsWith("content://", ignoreCase = true)) {
                runCatching { PlatformFiles.displayNameForPath(result.outputPath) }
                    .getOrDefault(result.outputPath)
            } else {
                result.outputPath
            }
            "Exported backup (${AttachmentConstants.formatFileSize(result.sizeBytes)}, ${result.attachmentCount} file(s)) to $displayTarget"
        }
        is BackupExportResult.Failure -> "Export failed: ${result.reason}"
    }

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
            repositories = BoardBuddyRepositories.fromDatabase(
                database = database,
                attachmentsDir = AppPaths.attachmentsDir,
                writeMutex = writeMutex
            )
        )
    }
}
