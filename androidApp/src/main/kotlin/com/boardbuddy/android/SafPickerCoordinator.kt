package com.boardbuddy.android

import com.boardbuddy.model.AttachmentTargetType
import kotlinx.coroutines.CompletableDeferred

internal enum class SafPickerKind {
    IMPORT_FILES,
    BACKUP_EXPORT,
    BACKUP_IMPORT
}

internal sealed interface SafResultDispatch<out T> {
    data object DeliveredToCaller : SafResultDispatch<Nothing>
    data object Ignored : SafResultDispatch<Nothing>
    data class Orphaned<T>(
        val value: T,
        val attachmentTarget: Pair<AttachmentTargetType, String>? = null
    ) : SafResultDispatch<T>
}

/**
 * Pure-Kotlin coordinator keeping armed SAF picker intent across Activity configuration changes
 * without holding any Activity, Context, or launcher references.
 */
internal class SafPickerCoordinator {

    private var currentAttachmentTarget: Pair<AttachmentTargetType, String>? = null
    private var armedKind: SafPickerKind? = null
    private var armedAttachmentTarget: Pair<AttachmentTargetType, String>? = null

    private var pendingImportFiles: CompletableDeferred<List<String>>? = null
    private var pendingBackupExport: CompletableDeferred<String?>? = null
    private var pendingBackupImport: CompletableDeferred<String?>? = null

    fun setActiveAttachmentTarget(target: Pair<AttachmentTargetType, String>?) {
        synchronized(this) {
            currentAttachmentTarget = target
        }
    }

    fun beginImportFiles(): CompletableDeferred<List<String>> = synchronized(this) {
        val deferred = CompletableDeferred<List<String>>()
        pendingImportFiles = deferred
        armedKind = SafPickerKind.IMPORT_FILES
        armedAttachmentTarget = currentAttachmentTarget
        deferred
    }

    fun beginBackupExport(): CompletableDeferred<String?> = synchronized(this) {
        val deferred = CompletableDeferred<String?>()
        pendingBackupExport = deferred
        armedKind = SafPickerKind.BACKUP_EXPORT
        armedAttachmentTarget = null
        deferred
    }

    fun beginBackupImport(): CompletableDeferred<String?> = synchronized(this) {
        val deferred = CompletableDeferred<String?>()
        pendingBackupImport = deferred
        armedKind = SafPickerKind.BACKUP_IMPORT
        armedAttachmentTarget = null
        deferred
    }

    fun onLaunchFailed(kind: SafPickerKind, deferred: CompletableDeferred<*>) {
        synchronized(this) {
            when (kind) {
                SafPickerKind.IMPORT_FILES -> if (pendingImportFiles === deferred) pendingImportFiles = null
                SafPickerKind.BACKUP_EXPORT -> if (pendingBackupExport === deferred) pendingBackupExport = null
                SafPickerKind.BACKUP_IMPORT -> if (pendingBackupImport === deferred) pendingBackupImport = null
            }
            if (armedKind == kind) {
                armedKind = null
                armedAttachmentTarget = null
            }
        }
    }

    /**
     * Clears only the caller-side deferred when a composition coroutine is cancelled (e.g.
     * during rotation), keeping [armedKind] alive so the recreated Activity can still handle
     * the incoming SAF result.
     */
    fun clearPendingDeferredOnly(kind: SafPickerKind, deferred: CompletableDeferred<*>) {
        synchronized(this) {
            when (kind) {
                SafPickerKind.IMPORT_FILES -> if (pendingImportFiles === deferred) pendingImportFiles = null
                SafPickerKind.BACKUP_EXPORT -> if (pendingBackupExport === deferred) pendingBackupExport = null
                SafPickerKind.BACKUP_IMPORT -> if (pendingBackupImport === deferred) pendingBackupImport = null
            }
        }
    }

    fun onImportFilesResult(uris: List<String>): SafResultDispatch<List<String>> = synchronized(this) {
        val pending = pendingImportFiles
        pendingImportFiles = null
        val wasArmed = armedKind == SafPickerKind.IMPORT_FILES
        val target = if (wasArmed) armedAttachmentTarget else null
        if (wasArmed) {
            armedKind = null
            armedAttachmentTarget = null
        }
        when {
            pending != null -> {
                pending.complete(uris)
                SafResultDispatch.DeliveredToCaller
            }
            wasArmed && uris.isNotEmpty() && target != null -> {
                SafResultDispatch.Orphaned(value = uris, attachmentTarget = target)
            }
            else -> SafResultDispatch.Ignored
        }
    }

    fun onBackupExportResult(uri: String?): SafResultDispatch<String?> = synchronized(this) {
        val pending = pendingBackupExport
        pendingBackupExport = null
        val wasArmed = armedKind == SafPickerKind.BACKUP_EXPORT
        if (wasArmed) {
            armedKind = null
            armedAttachmentTarget = null
        }
        when {
            pending != null -> {
                pending.complete(uri)
                SafResultDispatch.DeliveredToCaller
            }
            wasArmed && !uri.isNullOrBlank() -> {
                SafResultDispatch.Orphaned(value = uri)
            }
            else -> SafResultDispatch.Ignored
        }
    }

    fun onBackupImportResult(uri: String?): SafResultDispatch<String?> = synchronized(this) {
        val pending = pendingBackupImport
        pendingBackupImport = null
        val wasArmed = armedKind == SafPickerKind.BACKUP_IMPORT
        if (wasArmed) {
            armedKind = null
            armedAttachmentTarget = null
        }
        when {
            pending != null -> {
                pending.complete(uri)
                SafResultDispatch.DeliveredToCaller
            }
            wasArmed && !uri.isNullOrBlank() -> {
                SafResultDispatch.Orphaned(value = uri)
            }
            else -> SafResultDispatch.Ignored
        }
    }

    fun onActivityDestroyed(isChangingConfigurations: Boolean) {
        val importPending: CompletableDeferred<List<String>>?
        val exportPending: CompletableDeferred<String?>?
        val restorePending: CompletableDeferred<String?>?
        synchronized(this) {
            importPending = pendingImportFiles
            pendingImportFiles = null
            exportPending = pendingBackupExport
            pendingBackupExport = null
            restorePending = pendingBackupImport
            pendingBackupImport = null
            if (!isChangingConfigurations) {
                armedKind = null
                armedAttachmentTarget = null
            }
        }
        importPending?.complete(emptyList())
        exportPending?.complete(null)
        restorePending?.complete(null)
    }
}
