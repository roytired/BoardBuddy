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
    activity: ComponentActivity
) : AndroidFilePickerBridge {

    private val pickerMutex = Mutex()

    @Volatile
    private var pendingImportFiles: CompletableDeferred<List<String>>? = null

    @Volatile
    private var pendingBackupExport: CompletableDeferred<String?>? = null

    @Volatile
    private var pendingBackupImport: CompletableDeferred<String?>? = null

    private val openMultipleDocumentsLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            val deferred = pendingImportFiles
            pendingImportFiles = null
            deferred?.complete(uris.map { it.toString() })
        }

    private val createBackupDocumentLauncher: ActivityResultLauncher<String> =
        activity.registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            val deferred = pendingBackupExport
            pendingBackupExport = null
            deferred?.complete(uri?.toString())
        }

    private val openBackupDocumentLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val deferred = pendingBackupImport
            pendingBackupImport = null
            deferred?.complete(uri?.toString())
        }

    private suspend fun <T> runPicker(
        fallback: T,
        setPending: (CompletableDeferred<T>?) -> Unit,
        getPending: () -> CompletableDeferred<T>?,
        launch: () -> Unit
    ): T = pickerMutex.withLock {
        val deferred = CompletableDeferred<T>()
        setPending(deferred)
        try {
            withContext(Dispatchers.Main.immediate) { launch() }
            deferred.await()
        } catch (t: Throwable) {
            if (getPending() === deferred) {
                setPending(null)
            }
            if (t is CancellationException) throw t
            fallback
        }
    }

    override suspend fun pickFilesForImport(): List<String> = runPicker(
        fallback = emptyList(),
        setPending = { pendingImportFiles = it },
        getPending = { pendingImportFiles },
        launch = { openMultipleDocumentsLauncher.launch(arrayOf("*/*")) }
    )

    override suspend fun pickBackupExportPath(suggestedFileName: String): String? {
        val normalizedName = if (suggestedFileName.endsWith(".boardbuddy", ignoreCase = true)) {
            suggestedFileName
        } else {
            "$suggestedFileName.boardbuddy"
        }
        return runPicker(
            fallback = null,
            setPending = { pendingBackupExport = it },
            getPending = { pendingBackupExport },
            launch = { createBackupDocumentLauncher.launch(normalizedName) }
        )
    }

    override suspend fun pickBackupImportPath(): String? = runPicker(
        fallback = null,
        setPending = { pendingBackupImport = it },
        getPending = { pendingBackupImport },
        launch = {
            openBackupDocumentLauncher.launch(
                arrayOf("application/octet-stream", "application/zip", "*/*")
            )
        }
    )

    fun cancelPending() {
        pendingImportFiles?.complete(emptyList())
        pendingImportFiles = null
        pendingBackupExport?.complete(null)
        pendingBackupExport = null
        pendingBackupImport?.complete(null)
        pendingBackupImport = null
    }
}
