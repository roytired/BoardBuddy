package com.boardbuddy.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.boardbuddy.data.SqlDelightAssignmentRepository
import com.boardbuddy.data.SqlDelightAttachmentRepository
import com.boardbuddy.data.SqlDelightNoteRepository
import com.boardbuddy.data.SqlDelightScheduleRepository
import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.ui.BoardBuddyApp
import kotlinx.coroutines.delay
import java.awt.Dimension
import java.nio.file.Files

fun main(args: Array<String>) = application {
    val isSmokeTest = args.contains("--smoke-test")
    val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)

    val smokeTestAttachmentsDir = remember {
        if (isSmokeTest) Files.createTempDirectory("boardbuddy-smoke-attachments").toFile() else null
    }

    val databaseDriver = remember {
        if (isSmokeTest) {
            DatabaseDriverFactory().createDriver(dbPath = null)
        } else {
            AppPaths.ensureDirectories()
            DatabaseDriverFactory().createDriver(dbPath = AppPaths.databasePath())
        }
    }
    val database = remember(databaseDriver) {
        BoardBuddyDatabase(databaseDriver)
    }
    val subjectRepository = remember(database) {
        SqlDelightSubjectRepository(database)
    }
    val scheduleRepository = remember(database) {
        SqlDelightScheduleRepository(database)
    }
    val assignmentRepository = remember(database) {
        SqlDelightAssignmentRepository(database)
    }
    val noteRepository = remember(database) {
        SqlDelightNoteRepository(database)
    }
    val attachmentRepository = remember(database) {
        val attachmentsDir = smokeTestAttachmentsDir?.absolutePath ?: AppPaths.attachmentsDir
        SqlDelightAttachmentRepository(database, attachmentsDir)
    }

    Window(
        onCloseRequest = {
            databaseDriver.close()
            smokeTestAttachmentsDir?.deleteRecursively()
            exitApplication()
        },
        title = "BoardBuddy",
        state = windowState
    ) {
        window.minimumSize = Dimension(960, 640)

        BoardBuddyApp(
            subjectRepository = subjectRepository,
            scheduleRepository = scheduleRepository,
            assignmentRepository = assignmentRepository,
            noteRepository = noteRepository,
            attachmentRepository = attachmentRepository
        )

        if (isSmokeTest) {
            LaunchedEffect(Unit) {
                delay(1000L)
                println("BOARDBUDDY_SMOKE_TEST_OK")
                databaseDriver.close()
                smokeTestAttachmentsDir?.deleteRecursively()
                exitApplication()
            }
        }
    }
}
