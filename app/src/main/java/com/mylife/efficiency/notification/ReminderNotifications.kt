package com.mylife.efficiency.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mylife.efficiency.MainActivity
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.ReminderKind

/**
 * 提醒通知的唯一出口。
 *
 * 只有一个渠道：三类提醒（任务/日程/习惯）都用它。
 * 拆成三个渠道反而会让用户在系统设置里面对三个开关——设置页已经有分模块开关了。
 */
object ReminderNotifications {

    /** 渠道 id，改了要同步改设置页的说明。 */
    const val CHANNEL_REMINDERS = "reminders"

    /** 建渠道。Android 8.0+ 必须建，重复调用是幂等的。 */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * 是否允许发通知。
     *
     * Android 13+ 需要运行时权限，13 以下只要系统通知没被关掉就行；
     * 一律用 [NotificationManagerCompat.areNotificationsEnabled] 兜底，
     * 避免"权限给了但用户在系统里关掉了"这种情况仍然弹通知。
     */
    fun canNotify(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** 发一条提醒。渠道不存在或权限缺失时静默失败，不抛给调用方。 */
    fun notify(context: Context, kind: ReminderKind, targetId: Long, title: String, requestCode: Int) {
        if (!canNotify(context)) return
        ensureChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(context.getString(bodyResOf(kind)))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(bodyResOf(kind))))
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(kindNotificationId(kind, targetId), notification)
        }
    }

    private fun bodyResOf(kind: ReminderKind): Int = when (kind) {
        ReminderKind.TASK -> R.string.reminder_body_task
        ReminderKind.EVENT -> R.string.reminder_body_event
        ReminderKind.HABIT -> R.string.reminder_body_habit
        ReminderKind.INTERVAL -> R.string.reminder_body_interval
    }

    /** 通知 id：每次提醒用独立 id，互不覆盖。 */
    fun kindNotificationId(kind: ReminderKind, targetId: Long): Int =
        ReminderCode.of(kind, targetId)
}

/** requestCode / 通知 id 的统一算法，闹钟与通知必须一致才能覆盖而不是叠加。 */
internal object ReminderCode {
    fun of(kind: ReminderKind, targetId: Long): Int =
        (targetId % 100_000L).toInt() * 10 + kind.ordinal
}