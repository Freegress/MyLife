package com.mylife.efficiency.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mylife.efficiency.domain.model.ReminderKind

/**
 * 闹钟响铃入口。
 *
 * 只做一件事：把 Intent 里带的提醒内容发成通知。
 * 不去操作数据库——广播接收器的生命周期很短，
 * 提醒台账的滚动（每天重复的习惯）由下次 App 启动时的 ReminderSync 负责，
 * 这样即使这里被系统杀掉也不会产生半截数据。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kindName = intent.getStringExtra(EXTRA_KIND) ?: return
        val kind = runCatching { ReminderKind.valueOf(kindName) }.getOrNull() ?: return
        val targetId = intent.getLongExtra(EXTRA_TARGET_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank {
            context.getString(com.mylife.efficiency.R.string.app_name)
        }
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, ReminderCode.of(kind, targetId))
        ReminderNotifications.notify(context, kind, targetId, title, requestCode)
    }

    companion object {
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_TARGET_ID = "extra_target_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_REQUEST_CODE = "extra_request_code"
    }
}