package com.mylife.efficiency.notification

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import com.mylife.efficiency.ui.screens.focus.deadline
import com.mylife.efficiency.ui.screens.focus.formatClock
import java.time.Instant

/** 系统自己绘制走动的时钟，只在暂停、恢复或调整目标时更新通知。 */
internal class FocusNotifications(private val context: Context) {
    private val scheduler = AlarmScheduler(context)

    fun render(current: FocusSession?, enabled: Boolean) {
        val manager = NotificationManagerCompat.from(context)
        scheduler.schedule(AlarmScheduler.FOCUS, current?.deadline())
        if (current == null || !enabled) {
            manager.cancel(ReminderNotifications.TIMER_ID)
            return
        }
        manager.cancel(ReminderNotifications.FINISH_ID)
        val running = current.status == FocusStatus.RUNNING
        val end = current.deadline()
        val countdown = current.plannedSeconds != null
        val label = if (!running) "专注已暂停" else if (countdown) "专注倒计时" else "专注正计时"
        val builder = ReminderNotifications.builder(context, ReminderNotifications.TIMER, label, "focus")
            .setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(android.app.Notification.CATEGORY_PROGRESS)
        if (running) {
            val start = (current.segmentStartedAt ?: current.startedAt).minusSeconds(current.elapsedSeconds)
            builder.setWhen((end ?: start).toEpochMilli()).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(countdown)
                .setContentText(when {
                    !countdown -> "正在计时"
                    current.plannedSeconds!! < 60 -> "目标 ${current.plannedSeconds} 秒"
                    else -> "目标 ${current.plannedSeconds / 60} 分钟"
                })
        } else {
            val seconds = current.plannedSeconds?.minus(current.elapsedSeconds) ?: current.elapsedSeconds
            builder.setShowWhen(false).setContentText((if (countdown) "剩余 " else "已专注 ") + formatClock(seconds))
        }
        val id = current.id.toString()
        builder.addAction(0, if (running) "暂停" else "继续",
            ReminderNotifications.command(context, if (running) "pause" else "resume", id))
        builder.addAction(0, "结束", ReminderNotifications.command(context, "finish", id))
        ReminderNotifications.post(context, ReminderNotifications.TIMER, ReminderNotifications.TIMER_ID, builder)
    }

    fun completed(seconds: Int, restMinutes: Int, end: Instant) {
        if (Instant.now() > end.plusSeconds(3600)) return
        val text = if (Instant.now() < end.plusSeconds(restMinutes * 60L))
            "已专注 ${formatClock(seconds.toLong())}，休息一下吧" else "本轮已完成"
        ReminderNotifications.post(context, ReminderNotifications.FINISH, ReminderNotifications.FINISH_ID,
            ReminderNotifications.builder(context, ReminderNotifications.FINISH, "专注时间到", "focus")
                .setPriority(NotificationCompat.PRIORITY_HIGH).setContentText(text))
    }
}
