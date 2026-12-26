package com.mylife.efficiency.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        withContainer(context) { container ->
            container.reminderSync.refresh(force = true, resetTime = intent.action == Intent.ACTION_TIME_CHANGED)
            container.focusTimer.handle("refresh")
        }
    }
}
