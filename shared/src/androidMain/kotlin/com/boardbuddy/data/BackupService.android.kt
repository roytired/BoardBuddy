package com.boardbuddy.data

import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult

actual object BackupService {
    // Full SAF + SQLite snapshot/restore lands in Milestone A2.
    actual suspend fun exportBackup(
        dbPath: String,
        attachmentsDir: String,
        outputZipPath: String,
        nowMillis: Long
    ): BackupExportResult = BackupExportResult.Failure(
        "Android backup export will be enabled in Milestone A2."
    )

    actual suspend fun restoreBackup(
        zipPath: String,
        dbPath: String,
        attachmentsDir: String,
        backupsDir: String,
        closeActiveDriver: suspend () -> Unit,
        reopenDriver: suspend () -> Unit,
        nowMillis: Long
    ): BackupRestoreResult = BackupRestoreResult.Failure(
        "Android backup restore will be enabled in Milestone A2."
    )
}
