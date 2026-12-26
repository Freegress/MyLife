package com.mylife.efficiency.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.reminder.IntervalRules
import java.time.Instant

/**
 * 定时提醒的闹钟调度。
 *
 * 为什么不用 ReminderSync 那套台账：定时提醒是**滚动链**而不是"某个业务对象的派生属性"，
 * 它响过之后的下一次只能由自己往后推（now + k×interval），
 * 所以每响一次就在 [IntervalReceiver] 里把下一次排上，链就不会断。
 *
 * 精度与 [AlarmScheduler] 一致：setAndAllowWhileIdle，接受 Doze 下几分钟延迟。
 */
class IntervalAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /** 排入（覆盖）一条定时提醒；[triggerAt] 必须是未来时刻。 */
    fun schedule(reminder: IntervalReminder, triggerAt: Instant) {
        val manager = alarmManager ?: return
        if (!triggerAt.isAfter(Instant.now())) return
        runCatching {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt.toEpochMilli(),
                pendingIntent(reminder, triggerAt, PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }
    }

    /** 取消某条提醒（删除 / 关闭 / 改间隔时都会先取消再重排）。 */
    fun cancel(reminder: IntervalReminder) {
        val manager = alarmManager ?: return
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(context, requestCodeOf(reminder.id), intentOf(reminder, null), flags)
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
    }

    private fun pendingIntent(reminder: IntervalReminder, triggerAt: Instant, extraFlags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCodeOf(reminder.id),
            intentOf(reminder, triggerAt),
            extraFlags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun intentOf(reminder: IntervalReminder, triggerAt: Instant?): Intent =
        Intent(context, IntervalReceiver::class.java).apply {
            putExtra(IntervalReceiver.EXTRA_ID, reminder.id)
            putExtra(IntervalReceiver.EXTRA_TITLE, reminder.title)
            putExtra(IntervalReceiver.EXTRA_INTERVAL, reminder.intervalMinutes)
            putExtra(IntervalReceiver.EXTRA_TRIGGER_AT, triggerAt?.toEpochMilli() ?: 0L)
            putExtra(IntervalReceiver.EXTRA_REQUEST_CODE, requestCodeOf(reminder.id))
        }

    companion object {
        /**
         * requestCode 与任务/日程/习惯不重叠：后者用 targetId×10+ordinal（< 1,000,000），
         * 这里用 1,000,000 起的段位。
         */
        fun requestCodeOf(id: Long): Int = 1_000_000 + (id % 100_000L).toInt()

        /** 间隔的合法范围（对外暴露给界面做校验，避免两处口径漂移）。 */
        fun coerceMinutes(raw: Int): Int = IntervalRules.coerceIntervalMinutes(raw)
    }
}