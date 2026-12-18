package com.boardbuddy.ui.navigation

import androidx.compose.ui.unit.dp
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.resolveWindowSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WindowSizeAndCapabilitiesTest {

    @Test
    fun resolveWindowSizeClassifiesCompactMediumAndExpandedThresholds() {
        assertEquals(BoardBuddyWindowSize.COMPACT, resolveWindowSize(320.dp))
        assertEquals(BoardBuddyWindowSize.COMPACT, resolveWindowSize(360.dp))
        assertEquals(BoardBuddyWindowSize.COMPACT, resolveWindowSize(599.dp))

        assertEquals(BoardBuddyWindowSize.MEDIUM, resolveWindowSize(600.dp))
        assertEquals(BoardBuddyWindowSize.MEDIUM, resolveWindowSize(720.dp))
        assertEquals(BoardBuddyWindowSize.MEDIUM, resolveWindowSize(839.dp))

        assertEquals(BoardBuddyWindowSize.EXPANDED, resolveWindowSize(840.dp))
        assertEquals(BoardBuddyWindowSize.EXPANDED, resolveWindowSize(1280.dp))
    }

    @Test
    fun platformCapabilitiesDefaultsKeepOptionalPlatformAffordancesOff() {
        val defaults = PlatformCapabilities()
        assertFalse(defaults.isTraySupported)
        assertFalse(defaults.isStartupToggleSupported)
        assertFalse(defaults.showDesktopTrayCard)
        assertFalse(defaults.supportsOpenFolder)
        assertFalse(defaults.supportsRevealInFileManager)
        assertFalse(defaults.supportsFileDragAndDrop)
        assertFalse(defaults.supportsKeyboardShortcuts)
        assertFalse(defaults.showAndroidNotificationCard)
        assertEquals(NotificationPermissionStatus.NOT_APPLICABLE, defaults.notificationPermissionStatus)
    }
}
