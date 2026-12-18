package com.boardbuddy.android

import android.app.Application
import com.boardbuddy.platform.AndroidPlatformContext
import com.boardbuddy.platform.AppPaths

class BoardBuddyApplication : Application() {

    val container: BoardBuddyAppContainer by lazy { BoardBuddyAppContainer() }

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformContext.initialize(this)
        AppPaths.ensureDirectories()
    }
}
