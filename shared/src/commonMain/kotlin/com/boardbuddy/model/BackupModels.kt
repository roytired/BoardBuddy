package com.boardbuddy.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupManifest(
    val formatVersion: Int = 1,
    val schemaVersion: Long,
    val appVersion: String = "0.1.0",
    val createdAtEpochMillis: Long,
    val attachmentCount: Int
)

sealed interface BackupExportResult {
    data class Success(
        val outputPath: String,
        val attachmentCount: Int,
        val sizeBytes: Long
    ) : BackupExportResult

    data class Failure(val reason: String) : BackupExportResult
}

sealed interface BackupRestoreResult {
    data class Success(
        val manifest: BackupManifest,
        val safetyBackupPath: String?,
        val restoredAttachmentCount: Int
    ) : BackupRestoreResult

    data class Failure(val reason: String) : BackupRestoreResult
}

/**
 * Runtime capabilities reported by the Desktop host (Tray & packaged Windows startup).
 */
data class DesktopCapabilities(
    val isTraySupported: Boolean = false,
    val isStartupToggleSupported: Boolean = false,
    val startupToggleUnsupportedReason: String? = null
)
