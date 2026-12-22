package com.boardbuddy.android

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.boardbuddy.platform.AndroidFilePickerBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Registers SAF [ActivityResultLauncher]s during [ComponentActivity.onCreate] and exposes
 * suspendable picker operations to [com.boardbuddy.platform.PlatformFiles].
 */
class SafFilePickerBridge(
    activity: ComponentActivity,
    private val container: BoardBuddyAppContainer
) : AndroidFilePickerBridge {

    private val pickerMutex = Mutex()
    private val coordinator = container.safPickerCoordinator

    private val openMultipleDocumentsLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            container.handleSafImportFilesResult(uris.map { it.toString() })
        }

    private val createBackupDocumentLauncher: ActivityResultLauncher<String> =
        activity.registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            container.handleSafBackupExportResult(uri?.toString())
        }

    private val openBackupDocumentLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            container.handleSafBackupImportResult(uri?.toString())
        }

    private suspend fun <T> runPicker(
        kind: SafPickerKind,
        fallback: T,
        begin: () -> CompletableDeferred<T>,
        launch: () -> Unit
    ): T = pickerMutex.withLock {
        val deferred = begin()
        try {
            withContext(Dispatchers.Main.immediate) { launch() }
            deferred.await()
        } catch (ce: CancellationException) {
            coordinator.clearPendingDeferredOnly(kind, deferred)
            throw ce
        } catch (_: Throwable) {
            coordinator.onLaunchFailed(kind, deferred)
            fallback
        }
    }

    override suspend fun pickFilesForImport(): List<String> = runPicker(
        kind = SafPickerKind.IMPORT_FILES,
        fallback = emptyList(),
        begin = coordinator::beginImportFiles,
        launch = { openMultipleDocumentsLauncher.launch(arrayOf("*/*")) }
    )

    override suspend fun pickBackupExportPath(suggestedFileName: String): String? {
        val normalizedName = if (suggestedFileName.endsWith(".boardbuddy", ignoreCase = true)) {
            suggestedFileName
        } else {
            "$suggestedFileName.boardbuddy"
        }
        return runPicker(
            kind = SafPickerKind.BACKUP_EXPORT,
            fallback = null,
            begin = coordinator::beginBackupExport,
            launch = { createBackupDocumentLauncher.launch(normalizedName) }
        )
    }

    override suspend fun pickBackupImportPath(): String? = runPicker(
        kind = SafPickerKind.BACKUP_IMPORT,
        fallback = null,
        begin = coordinator::beginBackupImport,
        launch = {
            openBackupDocumentLauncher.launch(
                arrayOf("application/octet-stream", "application/zip", "*/*")
            )
        }
    )

    fun onDestroy(isChangingConfigurations: Boolean) {
        coordinator.onActivityDestroyed(isChangingConfigurations)
    }
}
