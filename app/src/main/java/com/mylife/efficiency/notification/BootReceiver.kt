package com.mylife.efficiency.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mylife.efficiency.EfficiencyApplication

/**
 * 重启 / 改时间 / 换时区 / 应用被覆盖安装后重排闹钟。
 *
 * AlarmManager 里的闹钟在重启后全部丢失，这是系统行为，不是 bug——
 * 所以每次这类广播都要按台账重新排一遍。排的部分交给 ReminderSync，
 * 它算的是"按当前设置与数据应该有哪些提醒"，因此天然能处理：
 * 关机期间错过的提醒（过期即丢弃）、改过的重复规则、被删掉的任务。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return
        val application = context.applicationContext as? EfficiencyApplication ?: return
        application.container.reminderSync.requestSync()
        application.container.intervalSync.requestSync()
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}