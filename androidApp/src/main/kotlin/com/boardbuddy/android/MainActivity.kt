package com.boardbuddy.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.boardbuddy.android.reminders.NotificationDispatchResult
import com.boardbuddy.android.reminders.ReminderChannels
import com.boardbuddy.android.reminders.ReminderDeepLinkIntent
import com.boardbuddy.android.reminders.ReminderNotifier
import com.boardbuddy.android.reminders.ReminderScheduler
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.platform.AndroidPlatformContext
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.ui.BoardBuddyApp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {

    private var safPickerBridge: SafFilePickerBridge? = null
    private var requestNotificationPermissionLauncher: ActivityResultLauncher<String>? = null
    private var pendingUserPermissionRequestAtMs: Long? = null
    private val notificationPermissionStatusState = mutableStateOf(NotificationPermissionStatus.NOT_APPLICABLE)
    private val resumeClockTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidPlatformContext.initialize(applicationContext)
        AppPaths.ensureDirectories()
        ReminderChannels.ensureChannels(applicationContext)

        SafFilePickerBridge(this).also {
            safPickerBridge = it
            AndroidPlatformContext.attachFilePickerBridge(it)
        }

        requestNotificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val launchedAtMs = pendingUserPermissionRequestAtMs
            pendingUserPermissionRequestAtMs = null
            getSharedPreferences("boardbuddy_prefs", MODE_PRIVATE).edit {
                putBoolean("notif_permission_prompted", true)
            }
            notificationPermissionStatusState.value = resolveNotificationPermissionStatus()
            if (granted) {
                ReminderScheduler.syncScheduleAsync(applicationContext)
            } else if (launchedAtMs != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val elapsedMs = SystemClock.elapsedRealtime() - launchedAtMs
                val suppressedByOs = elapsedMs < 350L &&
                    !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                if (suppressedByOs) {
                    openAppNotificationSettings()
                }
            }
        }
        notificationPermissionStatusState.value = resolveNotificationPermissionStatus()

        val container = (application as BoardBuddyApplication).container
        handleDeepLinkIntent(intent, container)

        val lightNavDarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, lightNavDarkScrim)
        )

        setContent {
            val activeSession by container.session.collectAsState()
            val postRestoreMessage by container.pendingPostRestoreMessage.collectAsState()
            val pendingDeepLink by container.pendingDeepLink.collectAsState()
            val whiteboardState by container.whiteboardState.collectAsState()
            val permissionStatus by notificationPermissionStatusState
            val clockRefreshTrigger by resumeClockTick

            var startupPromptAttempted by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!startupPromptAttempted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    startupPromptAttempted = true
                    val prefs = getSharedPreferences("boardbuddy_prefs", MODE_PRIVATE)
                    val alreadyPrompted = prefs.getBoolean("notif_permission_prompted", false)
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!alreadyPrompted && !granted) {
                        val launched = runCatching {
                            requestNotificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }.isSuccess
                        if (launched) {
                            prefs.edit { putBoolean("notif_permission_prompted", true) }
                        }
                    }
                }
            }

            var lastKnownSettings by remember { mutableStateOf(container.lastKnownSettings) }
            val observedSettings by remember(activeSession) {
                activeSession?.settingsRepository?.observeSettings() ?: flowOf(lastKnownSettings)
            }.collectAsState(initial = lastKnownSettings)

            LaunchedEffect(activeSession, observedSettings) {
                if (activeSession != null) {
                    lastKnownSettings = observedSettings
                    container.updateCachedSettings(observedSettings)
                }
            }

            val currentSettings = if (activeSession != null) observedSettings else lastKnownSettings
            var topBarIsDark by remember { mutableStateOf(true) }

            LaunchedEffect(topBarIsDark, currentSettings.themeMode) {
                val statusStyle = if (topBarIsDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                val navStyle = if (currentSettings.themeMode == ThemeMode.DARK) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, lightNavDarkScrim)
                }
                enableEdgeToEdge(statusBarStyle = statusStyle, navigationBarStyle = navStyle)
            }

            val platformCapabilities = remember(permissionStatus) {
                PlatformCapabilities(
                    platformName = "Android",
                    isTraySupported = false,
                    isStartupToggleSupported = false,
                    showDesktopTrayCard = false,
                    supportsOpenFolder = false,
                    supportsRevealInFileManager = false,
                    supportsFileDragAndDrop = false,
                    supportsKeyboardShortcuts = false,
                    showAndroidNotificationCard = true,
                    notificationPermissionStatus = permissionStatus
                )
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
                        platformCapabilities = platformCapabilities,
                        initialSettings = lastKnownSettings,
                        initialBannerMessage = postRestoreMessage,
                        onConsumeInitialBannerMessage = container::consumePostRestoreMessage,
                        pendingDeepLink = pendingDeepLink,
                        onConsumeDeepLink = container::consumeDeepLink,
                        clockRefreshTrigger = clockRefreshTrigger,
                        externalWhiteboardState = whiteboardState,
                        onExternalWhiteboardStateChange = container::updateWhiteboardState,
                        onReminderDataChanged = {
                            ReminderScheduler.syncScheduleAsync(applicationContext)
                        },
                        onSendTestNotification = {
                            when (val res = ReminderNotifier.postTestNotification(this@MainActivity)) {
                                NotificationDispatchResult.Posted -> "Test notification sent"
                                NotificationDispatchResult.PermissionRequired -> {
                                    requestNotificationPermission()
                                    "Allow notifications to receive BoardBuddy reminders"
                                }
                                NotificationDispatchResult.DisabledInSettings -> {
                                    openAppNotificationSettings()
                                    "Enable notifications in Android Settings"
                                }
                                is NotificationDispatchResult.Failed ->
                                    "Test notification failed: ${res.reason}"
                            }
                        },
                        onRequestNotificationPermission = ::requestNotificationPermission,
                        onOpenNotificationSettings = ::openAppNotificationSettings,
                        onTopBarIsDarkChanged = { topBarIsDark = it },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val container = (application as BoardBuddyApplication).container
        handleDeepLinkIntent(intent, container)
    }

    override fun onResume() {
        super.onResume()
        resumeClockTick.intValue++
        notificationPermissionStatusState.value = resolveNotificationPermissionStatus()
        ReminderScheduler.syncScheduleAsync(applicationContext)
    }

    override fun onDestroy() {
        safPickerBridge?.let { bridge ->
            AndroidPlatformContext.detachFilePickerBridge(bridge)
            bridge.cancelPending()
        }
        safPickerBridge = null
        requestNotificationPermissionLauncher = null
        super.onDestroy()
    }

    private fun handleDeepLinkIntent(intent: Intent?, container: BoardBuddyAppContainer) {
        val deepLink = ReminderDeepLinkIntent.parseAndConsumeDeepLink(intent)
        if (deepLink != null) {
            container.publishDeepLink(deepLink)
        }
    }

    private fun resolveNotificationPermissionStatus(): NotificationPermissionStatus {
        val areEnabled = ReminderChannels.areAnyReminderChannelsEnabled(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            return when {
                !granted -> NotificationPermissionStatus.NEEDS_PERMISSION
                !areEnabled -> NotificationPermissionStatus.DISABLED_IN_SETTINGS
                else -> NotificationPermissionStatus.GRANTED
            }
        }
        return if (areEnabled) {
            NotificationPermissionStatus.GRANTED
        } else {
            NotificationPermissionStatus.DISABLED_IN_SETTINGS
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingUserPermissionRequestAtMs = SystemClock.elapsedRealtime()
                val launcher = requestNotificationPermissionLauncher
                val launched = launcher != null && runCatching {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }.isSuccess
                if (!launched) {
                    pendingUserPermissionRequestAtMs = null
                    openAppNotificationSettings()
                }
                return
            }
        }
        openAppNotificationSettings()
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        val opened = runCatching { startActivity(intent) }.isSuccess
        if (!opened) {
            val fallbackIntent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
            runCatching { startActivity(fallbackIntent) }
        }
    }
}
