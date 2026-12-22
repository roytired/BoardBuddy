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

    override suspend fun pickFilesForImport(): List<String> = pickerMutex.withLock {
        val deferred = CompletableDeferred<List<String>>()
        pendingImportFiles = deferred
        try {
            withContext(Dispatchers.Main.immediate) {
                openMultipleDocumentsLauncher.launch(arrayOf("*/*"))
            }
            deferred.await()
        } catch (t: Throwable) {
            if (pendingImportFiles === deferred) {
                pendingImportFiles = null
            }
            if (t is CancellationException) throw t
            emptyList()
        }
    }

    override suspend fun pickBackupExportPath(suggestedFileName: String): String? = pickerMutex.withLock {
        val normalizedName = if (suggestedFileName.endsWith(".boardbuddy", ignoreCase = true)) {
            suggestedFileName
        } else {
            "$suggestedFileName.boardbuddy"
        }
        val deferred = CompletableDeferred<String?>()
        pendingBackupExport = deferred
        try {
            withContext(Dispatchers.Main.immediate) {
                createBackupDocumentLauncher.launch(normalizedName)
            }
            deferred.await()
        } catch (t: Throwable) {
            if (pendingBackupExport === deferred) {
                pendingBackupExport = null
            }
            if (t is CancellationException) throw t
            null
        }
    }

    override suspend fun pickBackupImportPath(): String? = pickerMutex.withLock {
        val deferred = CompletableDeferred<String?>()
        pendingBackupImport = deferred
        try {
            withContext(Dispatchers.Main.immediate) {
                openBackupDocumentLauncher.launch(
                    arrayOf("application/octet-stream", "application/zip", "*/*")
                )
            }
            deferred.await()
        } catch (t: Throwable) {
            if (pendingBackupImport === deferred) {
                pendingBackupImport = null
            }
            if (t is CancellationException) throw t
            null
        }
    }

    fun cancelPending() {
        pendingImportFiles?.complete(emptyList())
        pendingImportFiles = null
        pendingBackupExport?.complete(null)
        pendingBackupExport = null
        pendingBackupImport?.complete(null)
        pendingBackupImport = null
    }
}
