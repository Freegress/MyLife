package com.mylife.efficiency.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.Instant
import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.model.Reminder

/** 只登记队首和专注截止时间。权限在检查与登记之间也可能被用户撤销。 */
internal class AlarmScheduler(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)!!

    fun schedule(action: String, at: Instant?) {
        val pending = PendingIntent.getBroadcast(context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (at == null) {
            manager.cancel(pending)
            return
        }
        val millis = at.toEpochMilli()
        if (canBeExact(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
                return
            } catch (denied: SecurityException) {
                Log.w("MyLife", "Exact alarm unavailable, using ordinary reminder", denied)
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
    }

    /** 升级 0.4 后撤销旧版按条目注册的闹钟，避免多余的唤醒。 */
    fun removeLegacy(reminders: List<Reminder>, intervals: List<IntervalReminder>) {
        fun cancel(intent: Intent, code: Int) {
            val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            PendingIntent.getBroadcast(context, code, intent, flags)?.let { manager.cancel(it) }
        }
        val regular = Intent(context, ReminderReceiver::class.java)
        reminders.forEach { cancel(regular, it.requestCode) }
        val interval = Intent().setClassName(context, "${context.packageName}.notification.IntervalReceiver")
        intervals.forEach { cancel(interval, 1_000_000 + (it.id % 100_000L).toInt()) }
    }

    companion object {
        const val NEXT = "com.mylife.efficiency.NEXT"
        const val FOCUS = "com.mylife.efficiency.FOCUS_END"
        fun canBeExact(context: Context): Boolean = Build.VERSION.SDK_INT < 31 ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }
}
