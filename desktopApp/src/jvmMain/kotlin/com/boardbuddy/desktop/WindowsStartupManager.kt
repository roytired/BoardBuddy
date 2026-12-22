package com.boardbuddy.desktop

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Safely manages user-level Windows startup (`HKCU\...\Run`) only for packaged builds.
 * Stays safely disabled when running from `./gradlew run` dev mode (Guardrail #3).
 */
object WindowsStartupManager {

    private const val RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val VALUE_NAME = "BoardBuddy"

    private fun resolveRegExecutable(): String {
        val systemRoot = System.getenv("SystemRoot")?.takeIf { it.isNotBlank() }
        if (systemRoot != null) {
            val candidate = File(systemRoot, "System32\\reg.exe")
            if (candidate.isFile) return candidate.absolutePath
        }
        return "reg"
    }

    private fun runRegCommand(args: List<String>, timeoutSeconds: Long = 10L): Pair<Int, String> {
        val process = ProcessBuilder(args)
            .redirectErrorStream(true)
            .start()
        val outputBuilder = StringBuilder()
        val readerThread = Thread {
            runCatching {
                outputBuilder.append(process.inputStream.bufferedReader().readText())
            }
        }.apply {
            isDaemon = true
            start()
        }
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor(2, TimeUnit.SECONDS)
            readerThread.join(1_000L)
            error("Windows registry command timed out after ${timeoutSeconds}s.")
        }
        readerThread.join(2_000L)
        return process.exitValue() to outputBuilder.toString().trim()
    }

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
        val regExe = resolveRegExecutable()
        if (enabled) {
            val (exit, output) = runRegCommand(
                listOf(
                    regExe, "add", RUN_KEY,
                    "/v", VALUE_NAME,
                    "/t", "REG_SZ",
                    "/d", "\\\"${exe.absolutePath}\\\" --start-minimized",
                    "/f"
                )
            )
            if (exit != 0) {
                error("Windows registry update failed ($exit): $output")
            }
        } else {
            val (queryExit, _) = runRegCommand(
                listOf(regExe, "query", RUN_KEY, "/v", VALUE_NAME)
            )
            if (queryExit != 0) {
                // Value is already absent.
                return@runCatching
            }
            val (exit, output) = runRegCommand(
                listOf(
                    regExe, "delete", RUN_KEY,
                    "/v", VALUE_NAME,
                    "/f"
                )
            )
            if (exit != 0) {
                error("Windows registry update failed ($exit): $output")
            }
        }
    }
}
