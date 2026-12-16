package com.boardbuddy.data

import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.platform.PlatformUtil

/**
 * Portable `.boardbuddy` ZIP archive export and Windows-lock-safe Replace Restore.
 */
expect object BackupService {
    suspend fun exportBackup(
        dbPath: String,
        attachmentsDir: String,
        outputZipPath: String,
        nowMillis: Long = PlatformUtil.currentTimeMillis()
    ): BackupExportResult

    suspend fun restoreBackup(
        zipPath: String,
        dbPath: String,
        attachmentsDir: String,
        backupsDir: String,
        closeActiveDriver: suspend () -> Unit,
        reopenDriver: suspend () -> Unit,
        nowMillis: Long = PlatformUtil.currentTimeMillis()
    ): BackupRestoreResult
}
