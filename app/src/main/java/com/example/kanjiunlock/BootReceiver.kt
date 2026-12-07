package com.example.kanjiunlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the unlock listener after a reboot if the feature is enabled. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Prefs.isEnabled(context)) {
            UnlockService.start(context)
        }
    }
}
