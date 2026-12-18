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

enum class NotificationPermissionStatus {
    NOT_APPLICABLE,
    GRANTED,
    NEEDS_PERMISSION,
    DISABLED_IN_SETTINGS
}

/**
 * Cross-platform runtime capabilities reported by the host (Desktop JVM or Android).
 */
data class PlatformCapabilities(
    val platformName: String = "Desktop",
    val isTraySupported: Boolean = false,
    val isStartupToggleSupported: Boolean = false,
    val startupToggleUnsupportedReason: String? = null,
    val showDesktopTrayCard: Boolean = false,
    val supportsOpenFolder: Boolean = false,
    val supportsRevealInFileManager: Boolean = false,
    val supportsFileDragAndDrop: Boolean = false,
    val supportsKeyboardShortcuts: Boolean = false,
    val showAndroidNotificationCard: Boolean = false,
    val notificationPermissionStatus: NotificationPermissionStatus = NotificationPermissionStatus.NOT_APPLICABLE
)
