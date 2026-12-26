package com.mylife.efficiency.ui.screens.more

import android.app.ActivityManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mylife.efficiency.notification.AlarmScheduler
import com.mylife.efficiency.notification.ReminderNotifications
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.widget.TodayWidget

@Composable
internal fun NotificationSettings(enabled: Boolean) {
    val context = LocalContext.current
    val pkg = context.packageName
    val uri = Uri.fromParts("package", pkg, null)
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .recoverCatching { context.startActivity(details) }
            .onFailure { message("请在手机设置中找到 MyLife") }
    }
    fun channel(id: String) {
        if (ReminderNotifications.permitted(context)) {
            open(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg).putExtra(Settings.EXTRA_CHANNEL_ID, id))
        } else {
            open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        }
    }
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    val allowed = remember(revision) { ReminderNotifications.canNotify(context) }
    val timerAllowed = remember(revision) { ReminderNotifications.canNotify(context, ReminderNotifications.TIMER) }
    val finishAllowed = remember(revision) { ReminderNotifications.canNotify(context, ReminderNotifications.FINISH) }
    val exact = remember(revision) { AlarmScheduler.canBeExact(context) }
    val restricted = remember(revision) { Build.VERSION.SDK_INT >= 28 &&
        context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true }
    val exempt = remember(revision) {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(pkg) == true
    }
    NotificationOption("通知权限", if (allowed) "已开启，可调整铃声、振动和锁屏显示" else "通知已关闭，手机将收不到提醒",
        if (allowed) "通知设置" else "去开启") { channel(ReminderNotifications.ALERTS) }
    NotificationOption("测试通知", "检查手机能否收到提醒", "发送测试") {
        if (!ReminderNotifications.test(context)) channel(ReminderNotifications.ALERTS)
    }
    if (Build.VERSION.SDK_INT >= 31) {
        NotificationOption("准时提醒", if (exact) "已允许设置精确闹钟" else "当前使用普通闹钟，提醒和专注结束可能延迟",
            if (exact) "管理" else "去开启") { open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri)) }
    }
    if (enabled) {
        NotificationOption("专注计时", if (timerAllowed) "在通知栏查看和控制计时" else "计时通知已关闭", "通知设置") { channel(ReminderNotifications.TIMER) }
        NotificationOption("专注结束", if (finishAllowed) "调整倒计时结束的声音和振动" else "专注结束提醒已关闭", "结束铃声") { channel(ReminderNotifications.FINISH) }
        NotificationOption("后台运行", when {
            restricted -> "系统已限制后台运行，提醒可能延迟"
            exempt -> "已允许不受电池优化限制"
            else -> "若锁屏后收不到提醒，请检查电池优化"
        }, "电池设置") { open(if (restricted) details else Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        NotificationOption("自启动", "部分手机需要在应用管理中允许自启动或后台活动", "应用信息") { open(details) }
    }
    val widgets = remember { AppWidgetManager.getInstance(context) }
    if (widgets?.isRequestPinAppWidgetSupported == true) {
        NotificationOption("今日安排", "在手机桌面查看任务和打卡", "添加小组件") {
            if (!widgets.requestPinAppWidget(ComponentName(context, TodayWidget::class.java), null, null)) {
                message("长按桌面，在小组件中选择「今日安排」")
            }
        }
    }
}

@Composable
private fun NotificationOption(title: String, hint: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onClick) { Text(action) }
    }
}
