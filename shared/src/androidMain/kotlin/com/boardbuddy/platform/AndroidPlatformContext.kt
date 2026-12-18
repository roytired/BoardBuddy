package com.boardbuddy.platform

import android.content.Context

/**
 * Holds the application [Context] initialized at Android process startup.
 */
object AndroidPlatformContext {
    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        requireNotNull(appContext) {
            "AndroidPlatformContext.initialize(context) must be called before accessing Android platform services."
        }
}
