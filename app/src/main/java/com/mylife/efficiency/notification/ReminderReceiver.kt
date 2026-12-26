package com.mylife.efficiency.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.mylife.efficiency.EfficiencyApplication
import com.mylife.efficiency.di.AppContainer
import kotlinx.coroutines.*

/** 用 goAsync 覆盖读库、操作和下次闹钟登记，避免 onReceive 返回后进程被提前回收。 */
internal fun BroadcastReceiver.withContainer(context: Context, work: suspend (AppContainer) -> Unit) {
    val app = context.applicationContext as? EfficiencyApplication ?: return
    val pending = goAsync()
    CoroutineScope(Dispatchers.Main.immediate).launch {
        try {
            withTimeout(8500) { work(app.container) }
        } catch (failure: Exception) {
            Log.e("MyLife", "Could not finish notification action", failure)
        } finally {
            pending?.finish()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val token = intent.data?.lastPathSegment
        withContainer(context) { container ->
            when (action) {
                AlarmScheduler.FOCUS, "pause", "resume", "finish" ->
                    container.focusTimer.handle(action, token?.toLongOrNull())
                AlarmScheduler.NEXT -> container.reminderSync.refresh(force = true)
                else -> AlertRef.parse(token)?.let { container.reminderSync.act(it, action) }
            }
        }
    }
}
