package com.mylife.efficiency.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mylife.efficiency.MainActivity
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.screens.habits.formatHabitValue
import java.time.LocalDate

internal object ReminderNotifications {
    const val ALERTS = "schedule_alerts"
    const val TIMER = "focus_time"
    const val FINISH = "focus_finish"
    const val POST_ID = 101
    const val TIMER_ID = 102
    const val FINISH_ID = 103
    const val TEST_ID = 104
    const val OPEN = "com.mylife.efficiency.OPEN"
    const val NEW_TASK = "com.mylife.efficiency.NEW_TASK"
    const val QUICK_FOCUS = "com.mylife.efficiency.QUICK_FOCUS"
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        fun create(id: String, title: String, importance: Int) {
            if (manager.getNotificationChannel(id) != null) return
            val channel = NotificationChannel(id, title, importance)
            if (importance == NotificationManager.IMPORTANCE_LOW) channel.setSound(null, null)
            else channel.enableVibration(true)
            manager.createNotificationChannel(channel)
        }
        create(ALERTS, "任务、习惯与日程", NotificationManager.IMPORTANCE_HIGH)
        create(TIMER, "专注计时", NotificationManager.IMPORTANCE_LOW)
        create(FINISH, "专注结束", NotificationManager.IMPORTANCE_HIGH)
    }

    fun permitted(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun canNotify(context: Context, channel: String = ALERTS): Boolean =
        permitted(context) && (context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(channel)?.importance ?: 0) > NotificationManager.IMPORTANCE_NONE

    fun open(context: Context, path: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = OPEN
            data = Uri.parse("mylife://open/$path")
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, 0, intent, FLAGS)
    }

    fun command(context: Context, action: String, token: String): PendingIntent =
        PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            data = Uri.Builder().scheme("mylife").authority("command").appendPath(token).build()
        }, FLAGS)

    fun builder(context: Context, channel: String, title: String, path: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open(context, path))
            .setAutoCancel(true)

    @SuppressLint("MissingPermission")
    fun post(context: Context, channel: String, id: Int, builder: NotificationCompat.Builder, tag: String? = null): Boolean {
        if (!canNotify(context, channel)) return false
        return try {
            NotificationManagerCompat.from(context).notify(tag, id, builder.build())
            true
        } catch (_: SecurityException) { false }
    }

    fun test(context: Context): Boolean = post(context, ALERTS, TEST_ID,
        builder(context, ALERTS, "MyLife · 测试通知", "settings")
            .setContentText("通知已送达，可在系统设置调整声音、振动和横幅。"))

    fun cancel(context: Context, ref: AlertRef) {
        NotificationManagerCompat.from(context).cancel(ref.token, POST_ID)
    }

    fun show(context: Context, alert: Alert, data: AgendaData, update: Boolean = false) {
        val ref = alert.ref
        val notification = builder(context, ALERTS, alert.title, ref.token)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(update)
        fun action(label: String, name: String) {
            notification.addAction(0, label, command(context, name, ref.token))
        }
        when (ref.kind) {
            ReminderKind.TASK -> {
                notification.setContentText(context.getString(R.string.reminder_body_task))
                action("完成", "complete")
                action("稍后 10 分钟", "snooze")
                action("开始专注", "startFocus")
            }
            ReminderKind.HABIT -> {
                val h = data.habit(ref) ?: return
                val count = h.recordType == HabitRecordType.COUNT
                val value = data.record(ref)?.value ?: 0.0
                notification.setContentText(if (count) "已记录 ${formatHabitValue(value)} / ${formatHabitValue(h.targetValue)} ${h.unit}"
                    else context.getString(R.string.reminder_body_habit))
                if (h.recordType == HabitRecordType.CHECK || count) {
                    action(if (count) "+1${h.unit}" else "打卡", "complete")
                } else {
                    notification.addAction(0, "记录", open(context, ref.token))
                }
                action("稍后 10 分钟", "snooze")
                action("跳过", "skip")
            }
            else -> {
                val text = when (ref.kind) {
                    ReminderKind.ANNIVERSARY -> {
                        val days = ref.day.toEpochDay() - LocalDate.now(data.zone).toEpochDay()
                        if (days > 0) "还有 $days 天 · ${ref.day}" else "今天是纪念日"
                    }
                    ReminderKind.INTERVAL -> context.getString(R.string.reminder_body_interval)
                    else -> context.getString(R.string.reminder_body_event)
                }
                notification.setContentText(text)
                action("稍后 10 分钟", "snooze")
            }
        }
        post(context, ALERTS, POST_ID, notification, ref.token)
    }
}
