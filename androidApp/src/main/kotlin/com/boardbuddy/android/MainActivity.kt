package com.boardbuddy.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.cash.sqldelight.db.SqlDriver
import com.boardbuddy.data.SqlDelightAssignmentRepository
import com.boardbuddy.data.SqlDelightAttachmentRepository
import com.boardbuddy.data.SqlDelightNoteRepository
import com.boardbuddy.data.SqlDelightScheduleRepository
import com.boardbuddy.data.SqlDelightSettingsRepository
import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.platform.AndroidPlatformContext
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.ui.BoardBuddyApp
import kotlinx.coroutines.sync.Mutex

class MainActivity : ComponentActivity() {

    private var activeDriver: SqlDriver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidPlatformContext.initialize(applicationContext)
        AppPaths.ensureDirectories()

        val lightNavDarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, lightNavDarkScrim)
        )

        val driver = DatabaseDriverFactory().createDriver(AppPaths.databasePath()).also {
            activeDriver = it
        }
        val database = BoardBuddyDatabase(driver)
        val writeMutex = Mutex()

        val subjectRepository = SqlDelightSubjectRepository(database, writeMutex = writeMutex)
        val scheduleRepository = SqlDelightScheduleRepository(database, writeMutex = writeMutex)
        val assignmentRepository = SqlDelightAssignmentRepository(database, writeMutex = writeMutex)
        val noteRepository = SqlDelightNoteRepository(database, writeMutex = writeMutex)
        val attachmentRepository = SqlDelightAttachmentRepository(
            database = database,
            attachmentsDir = AppPaths.attachmentsDir,
            writeMutex = writeMutex
        )
        val settingsRepository = SqlDelightSettingsRepository(database, writeMutex = writeMutex)

        setContent {
            val settings by settingsRepository.observeSettings().collectAsState(initial = AppSettings())

            LaunchedEffect(settings.themeMode) {
                if (settings.themeMode == ThemeMode.DARK) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, lightNavDarkScrim)
                    )
                }
            }

            BoardBuddyApp(
                subjectRepository = subjectRepository,
                scheduleRepository = scheduleRepository,
                assignmentRepository = assignmentRepository,
                noteRepository = noteRepository,
                attachmentRepository = attachmentRepository,
                settingsRepository = settingsRepository,
                initialSettings = settings
            )
        }
    }

    override fun onDestroy() {
        activeDriver?.close()
        activeDriver = null
        super.onDestroy()
    }
}
