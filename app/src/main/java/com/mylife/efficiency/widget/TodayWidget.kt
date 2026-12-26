package com.mylife.efficiency.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.theme.AccentPalette
import com.mylife.efficiency.ui.theme.legibleOnLight
import android.widget.RemoteViews
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.notification.*
import com.mylife.efficiency.ui.screens.habits.HabitDayState
import com.mylife.efficiency.ui.screens.home.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        withContainer(context) { it.reminderSync.refresh(force = true) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle,
    ) {
        withContainer(context) { it.reminderSync.refresh() }
    }

    companion object {
        internal fun render(context: Context, data: AgendaData, day: LocalDate) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val heightKey = if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
            ids.forEach { id ->
                val height = manager.getAppWidgetOptions(id).getInt(heightKey, 176)
                val count = ((height - 56) / 40).coerceIn(1, 3)
                manager.updateAppWidget(id, views(context, data, day, count))
            }
        }

        internal fun views(context: Context, data: AgendaData, day: LocalDate, count: Int = 3): RemoteViews {
            val entries = homeDayEntries(day, data.tasks, data.habits, data.records, data.events, day, data.zone)
                .filterNot { it.done || it is HomeHabitEntry && it.state == HabitDayState.SKIPPED }
            val views = RemoteViews(context.packageName, R.layout.today_widget)
            val dark = when (data.settings.themeMode) {
                ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            val accent = AccentPalette.colorOf(data.settings.accentKey)
            val ink = if (dark) Color.WHITE else Color.rgb(25, 24, 21)
            val muted = if (dark) Color.LTGRAY else Color.rgb(112, 107, 101)
            val actionColor = if (dark) androidx.compose.ui.graphics.lerp(accent,
                androidx.compose.ui.graphics.Color.White, 0.34f) else legibleOnLight(accent)
            views.setInt(R.id.today_card, "setBackgroundResource",
                if (dark) R.drawable.widget_card_dark else R.drawable.widget_card)
            views.setTextColor(R.id.today_date, ink)
            views.setTextColor(R.id.today_add, Color.WHITE)
            views.setInt(R.id.today_add_bg, "setColorFilter", legibleOnLight(accent, 0.25f).toArgb())
            views.setTextViewText(R.id.today_date, "${day.monthValue}月${day.dayOfMonth}日  ·  今天")
            views.setOnClickPendingIntent(R.id.today_date, ReminderNotifications.open(context, "home"))
            views.setOnClickPendingIntent(R.id.today_add, ReminderNotifications.open(context, "new"))
            views.removeAllViews(R.id.today_rows)
            if (entries.isEmpty()) views.setTextViewText(R.id.today_date, "今天  ·  暂无待办")
            for (entry in entries.take(count)) {
                val ref = when (entry) {
                    is HomeTaskEntry -> AlertRef(ReminderKind.TASK, entry.task.id.toString(), day)
                    is HomeHabitEntry -> AlertRef(ReminderKind.HABIT, entry.habit.id.toString(), day)
                    is HomeEventEntry -> AlertRef(ReminderKind.EVENT, entry.event.id.toString(), day)
                }
                val label = when (entry) {
                    is HomeTaskEntry -> "完成"
                    is HomeHabitEntry -> when (entry.habit.recordType) {
                        HabitRecordType.CHECK -> "打卡"
                        HabitRecordType.COUNT -> "+1"
                        else -> "记录"
                    }
                    is HomeEventEntry -> "查看"
                }
                val open = ReminderNotifications.open(context, ref.token)
                val direct = entry is HomeTaskEntry || entry is HomeHabitEntry &&
                    entry.habit.recordType in listOf(HabitRecordType.CHECK, HabitRecordType.COUNT)
                val row = RemoteViews(context.packageName, R.layout.today_widget_row)
                val time = entry.startAt?.atZone(data.zone)?.format(DateTimeFormatter.ofPattern("HH:mm"))
                val info = time ?: if (entry is HomeHabitEntry) "习惯" else "任务"
                row.setTextColor(R.id.today_time, muted)
                row.setTextColor(R.id.today_title, ink)
                row.setTextColor(R.id.today_action, actionColor.toArgb())
                row.setTextViewText(R.id.today_time, info)
                row.setTextViewText(R.id.today_title, data.title(ref))
                row.setTextViewText(R.id.today_action, label)
                row.setOnClickPendingIntent(R.id.today_title, open)
                row.setOnClickPendingIntent(R.id.today_action,
                    if (direct) ReminderNotifications.command(context, "widget", ref.token) else open)
                views.addView(R.id.today_rows, row)
            }
            return views
        }
    }
}
