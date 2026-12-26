package com.mylife.efficiency.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mylife.efficiency.domain.model.Reminder

/**
 * 把提醒写进系统闹钟。
 *
 * 为什么用 AlarmManager 而不是 WorkManager：这三类提醒都是"到点就要响"的时刻型任务，
 * WorkManager 的最短周期与批量调度会让"28 分后提醒"变成"大概半小时后"。
 *
 * 精度选择：[AlarmManager.setAndAllowWhileIdle] 而不是 setExactAndAllowWhileIdle。
 * 后者需要 SCHEDULE_EXACT_ALARM 权限，而本应用没有"闹钟/日历必须准点"的硬需求，
 * 个人效率工具宁可少一个敏感权限——代价是深度省电（Doze）下可能延迟几分钟，
 * 这一点写进了设置页的说明与 docs/KNOWN_ISSUES.md。
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /** 排入（或覆盖）一条提醒。同一 requestCode 的旧闹钟会被替换而不是叠加。 */
    fun schedule(reminder: Reminder) {
        val manager = alarmManager ?: return
        val triggerAt = reminder.triggerAt.toEpochMilli()
        if (triggerAt <= System.currentTimeMillis()) return
        runCatching {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent(reminder, PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }
    }

    /** 取消一条提醒。用 FLAG_NO_CREATE 避免为"本来就不存在"的闹钟创建空壳。 */
    fun cancel(reminder: Reminder) {
        val manager = alarmManager ?: return
        val intent = intentOf(reminder)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(context, reminder.requestCode, intent, flags)
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
    }

    private fun intentOf(reminder: Reminder): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_KIND, reminder.kind.name)
            putExtra(ReminderReceiver.EXTRA_TARGET_ID, reminder.targetId)
            putExtra(ReminderReceiver.EXTRA_TITLE, reminder.title)
            putExtra(ReminderReceiver.EXTRA_REQUEST_CODE, reminder.requestCode)
        }

    private fun pendingIntent(reminder: Reminder, extraFlags: Int): PendingIntent {
        val flags = extraFlags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, reminder.requestCode, intentOf(reminder), flags)
    }
}