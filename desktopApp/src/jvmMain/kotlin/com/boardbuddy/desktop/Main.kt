package com.boardbuddy.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.ui.BoardBuddyApp
import kotlinx.coroutines.delay
import java.awt.Dimension

fun main(args: Array<String>) = application {
    val isSmokeTest = args.contains("--smoke-test")
    val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)

    val databaseDriver = remember {
        if (isSmokeTest) {
            DatabaseDriverFactory().createDriver(dbPath = null)
        } else {
            AppPaths.ensureDirectories()
            DatabaseDriverFactory().createDriver(dbPath = AppPaths.databasePath())
        }
    }
    val subjectRepository = remember(databaseDriver) {
        val database = BoardBuddyDatabase(databaseDriver)
        SqlDelightSubjectRepository(database)
    }

    Window(
        onCloseRequest = {
            databaseDriver.close()
            exitApplication()
        },
        title = "BoardBuddy",
        state = windowState
    ) {
        window.minimumSize = Dimension(960, 640)

        BoardBuddyApp(subjectRepository = subjectRepository)

        if (isSmokeTest) {
            LaunchedEffect(Unit) {
                delay(1000L)
                println("BOARDBUDDY_SMOKE_TEST_OK")
                databaseDriver.close()
                exitApplication()
            }
        }
    }
}
