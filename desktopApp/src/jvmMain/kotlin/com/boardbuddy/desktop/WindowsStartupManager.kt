package com.boardbuddy.desktop

import java.io.File

/**
 * Safely manages user-level Windows startup (`HKCU\...\Run`) only for packaged builds.
 * Stays safely disabled when running from `./gradlew run` dev mode (Guardrail #3).
 */
object WindowsStartupManager {

    private const val RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val VALUE_NAME = "BoardBuddy"

    private fun packagedExecutablePath(): File? {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        if (!osName.contains("win")) return null
        val appPath = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() } ?: return null
        val file = File(appPath)
        return file.takeIf { it.exists() && it.isFile && it.name.endsWith(".exe", ignoreCase = true) }
    }

    fun isStartupToggleSupported(): Boolean = packagedExecutablePath() != null

    fun unsupportedReason(): String? {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            !osName.contains("win") -> "Windows startup registration is only supported on Windows."
            packagedExecutablePath() == null ->
                "Available in packaged Windows builds (safely disabled when running via ./gradlew run dev mode)."
            else -> null
        }
    }

    fun setLaunchMinimizedOnStartup(enabled: Boolean): Result<Unit> = runCatching {
        val exe = packagedExecutablePath()
            ?: error("Startup toggle is only available in packaged Windows builds.")
        val args = if (enabled) {
            listOf(
                "reg", "add", RUN_KEY,
                "/v", VALUE_NAME,
                "/t", "REG_SZ",
                "/d", "\"${exe.absolutePath}\" --start-minimized",
                "/f"
            )
        } else {
            listOf(
                "reg", "delete", RUN_KEY,
                "/v", VALUE_NAME,
                "/f"
            )
        }
        val process = ProcessBuilder(args)
            .redirectErrorStream(true)
            .start()
        val exit = process.waitFor()
        // `reg delete` returns exit 1 when the key wasn't present, which is safe when disabling
        if (exit != 0 && enabled) {
            val output = process.inputStream.bufferedReader().readText().trim()
            error("Windows registry update failed ($exit): $output")
        }
    }
}
