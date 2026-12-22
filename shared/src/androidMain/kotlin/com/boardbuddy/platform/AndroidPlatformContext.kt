package com.boardbuddy.platform

import android.content.Context

/**
 * Activity-backed Storage Access Framework (SAF) bridge for picking files and backup archives.
 */
interface AndroidFilePickerBridge {
    suspend fun pickFilesForImport(): List<String>
    suspend fun pickBackupExportPath(suggestedFileName: String): String?
    suspend fun pickBackupImportPath(): String?
}

/**
 * Holds the application [Context] initialized at Android process startup and the active
 * Activity SAF picker bridge when the UI is foregrounded.
 */
object AndroidPlatformContext {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var filePickerBridge: AndroidFilePickerBridge? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        requireNotNull(appContext) {
            "AndroidPlatformContext.initialize(context) must be called before accessing Android platform services."
        }

    fun attachFilePickerBridge(bridge: AndroidFilePickerBridge) {
        filePickerBridge = bridge
    }

    fun detachFilePickerBridge(bridge: AndroidFilePickerBridge) {
        if (filePickerBridge === bridge) {
            filePickerBridge = null
        }
    }

    fun getFilePickerBridge(): AndroidFilePickerBridge? = filePickerBridge
}
