package com.boardbuddy.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.boardbuddy.android.BoardBuddyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = (appContext as? BoardBuddyApplication)?.container?.reminderScope
            ?: CoroutineScope(Dispatchers.IO)
        scope.launch {
            try {
                runCatching {
                    ReminderChannels.ensureChannels(appContext)
                    ReminderScheduler.syncScheduleNow(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
