package com.boardbuddy.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.platform.AndroidPlatformContext
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.ui.BoardBuddyApp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {

    private var safPickerBridge: SafFilePickerBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidPlatformContext.initialize(applicationContext)
        AppPaths.ensureDirectories()

        val bridge = SafFilePickerBridge(this).also {
            safPickerBridge = it
            AndroidPlatformContext.attachFilePickerBridge(it)
        }

        val container = (application as BoardBuddyApplication).container
        val lightNavDarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, lightNavDarkScrim)
        )

        setContent {
            val activeSession by container.session.collectAsState()
            val postRestoreMessage by container.pendingPostRestoreMessage.collectAsState()

            var lastKnownSettings by remember { mutableStateOf(AppSettings()) }
            val observedSettings by remember(activeSession) {
                activeSession?.settingsRepository?.observeSettings() ?: flowOf(lastKnownSettings)
            }.collectAsState(initial = lastKnownSettings)

            LaunchedEffect(activeSession, observedSettings) {
                if (activeSession != null) {
                    lastKnownSettings = observedSettings
                }
            }

            val currentSettings = if (activeSession != null) observedSettings else lastKnownSettings

            LaunchedEffect(currentSettings.themeMode) {
                if (currentSettings.themeMode == ThemeMode.DARK) {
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

            val sessionSnapshot = activeSession
            if (sessionSnapshot != null) {
                key(sessionSnapshot.generation) {
                    BoardBuddyApp(
                        subjectRepository = sessionSnapshot.subjectRepository,
                        scheduleRepository = sessionSnapshot.scheduleRepository,
                        assignmentRepository = sessionSnapshot.assignmentRepository,
                        noteRepository = sessionSnapshot.noteRepository,
                        attachmentRepository = sessionSnapshot.attachmentRepository,
                        settingsRepository = sessionSnapshot.settingsRepository,
                        initialSettings = lastKnownSettings,
                        initialBannerMessage = postRestoreMessage,
                        onConsumeInitialBannerMessage = container::consumePostRestoreMessage,
                        onExportBackup = container::exportBackup,
                        onRestoreBackup = container::restoreBackup
                    )
                }
            } else {
                BoardBuddyTheme(
                    themeMode = currentSettings.themeMode,
                    themePreset = currentSettings.themePreset
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = BoardBuddyColors.WorkspaceBg
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Restoring BoardBuddy backup...")
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        safPickerBridge?.let { bridge ->
            AndroidPlatformContext.detachFilePickerBridge(bridge)
            bridge.cancelPending()
        }
        safPickerBridge = null
        super.onDestroy()
    }
}
