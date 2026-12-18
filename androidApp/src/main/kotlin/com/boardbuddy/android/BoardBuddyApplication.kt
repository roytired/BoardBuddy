package com.boardbuddy.android

import android.app.Application
import com.boardbuddy.android.reminders.ReminderChannels
import com.boardbuddy.android.reminders.ReminderScheduler
import com.boardbuddy.platform.AndroidPlatformContext
import com.boardbuddy.platform.AppPaths

class BoardBuddyApplication : Application() {

    val container: BoardBuddyAppContainer by lazy {
        BoardBuddyAppContainer(
            onBackupRestored = { ReminderScheduler.syncScheduleAsync(this) }
        )
    }

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformContext.initialize(this)
        AppPaths.ensureDirectories()
        ReminderChannels.ensureChannels(this)
        ReminderScheduler.syncScheduleAsync(this)
    }
}
