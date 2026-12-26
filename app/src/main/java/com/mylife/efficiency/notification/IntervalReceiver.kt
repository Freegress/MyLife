package com.mylife.efficiency.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.domain.reminder.IntervalRules
import java.time.Instant

/**
 * 定时提醒的响铃入口。
 *
 * 做两件事：发通知、把下一次排上。
 * 不碰数据库——广播接收器生命周期太短，写库失败会把链子写断；
 * 链子只依赖 Intent 里带的 interval 与本次触发时刻，
 * 即使 App 被杀、数据被改，下次启动时 [IntervalSync] 会按库里的 anchor 重新对齐。
 */
class IntervalReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank {
            context.getString(com.mylife.efficiency.R.string.app_name)
        }
        val intervalMinutes = IntervalRules.coerceIntervalMinutes(
            intent.getIntExtra(EXTRA_INTERVAL, IntervalRules.MIN_INTERVAL_MINUTES),
        )
        val requestCode = intent.getIntExtra(
            EXTRA_REQUEST_CODE,
            IntervalAlarmScheduler.requestCodeOf(id),
        )

        ReminderNotifications.notify(
            context = context,
            kind = ReminderKind.INTERVAL,
            targetId = id,
            title = title,
            requestCode = requestCode,
        )

        scheduleNext(context, id, title, intervalMinutes)
    }

    private fun scheduleNext(context: Context, id: Long, title: String, intervalMinutes: Int) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = Instant.now()
        val next = now.plusSeconds(intervalMinutes.coerceAtLeast(1) * 60L)
        val alarmIntent = Intent(context, IntervalReceiver::class.java).apply {
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_INTERVAL, intervalMinutes)
            putExtra(EXTRA_TRIGGER_AT, next.toEpochMilli())
            putExtra(EXTRA_REQUEST_CODE, IntervalAlarmScheduler.requestCodeOf(id))
        }
        val pending = PendingIntent.getBroadcast(
            context,
            IntervalAlarmScheduler.requestCodeOf(id),
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), pending)
        }
    }

    companion object {
        const val EXTRA_ID = "extra_interval_id"
        const val EXTRA_TITLE = "extra_interval_title"
        const val EXTRA_INTERVAL = "extra_interval_minutes"
        const val EXTRA_TRIGGER_AT = "extra_interval_trigger_at"
        const val EXTRA_REQUEST_CODE = "extra_interval_request_code"
    }
}