package com.mylife.efficiency.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.provider.CalendarContract
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mylife.efficiency.EfficiencyApplication
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.screens.tasks.TaskEditorUiState
import com.mylife.efficiency.ui.screens.tasks.calendarIntent
import com.mylife.efficiency.widget.TodayWidget
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationTest {
    private val context = ApplicationProvider.getApplicationContext<EfficiencyApplication>()
    private val app = context.container
    private val manager = context.getSystemService(NotificationManager::class.java)!!
    private val zone = ZoneId.systemDefault()
    private val now = Instant.now()
    private val day = now.atZone(zone).toLocalDate()
    private val data = AgendaData(AppSettings(), emptyList(), emptyList(), emptyList(), emptyList(),
        emptyList(), emptyList(), zone)

    private suspend fun awaitResult(condition: suspend () -> Boolean) {
        withTimeout(12000L) { while (!condition()) delay(120L) }
    }

    private fun notification(tag: String?, id: Int = ReminderNotifications.POST_ID): Notification? =
        manager.activeNotifications.firstOrNull { it.tag == tag && it.id == id }?.notification

    @Test fun calendarOpensAnEditorWithTheCorrectDuration() {
        val draft = TaskEditorUiState(title = "读书", description = "第一章", plannedStartDate = day,
            plannedStartTime = LocalTime.of(15, 0), estimatedMinutes = "45").calendarIntent(zone)
        assertEquals(Intent.ACTION_INSERT, draft.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, draft.data)
        assertEquals("读书", draft.getStringExtra(CalendarContract.Events.TITLE))
        val start = draft.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)
        assertEquals(day.atTime(15, 0).atZone(zone).toInstant().toEpochMilli(), start)
        assertEquals(start + 45 * 60000, draft.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0))
    }

    @Test fun widgetInflatesAndIncludesOnlyUnfinishedRows() {
        val task = Task(1000, "每日练习", createdAt = now, updatedAt = now)
        val views = TodayWidget.views(context, data.copy(tasks = listOf(
            task.copy(id = 1001, status = TaskStatus.DONE), task, task.copy(id = 1002, title = "下一项"))), day, count = 1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val root = views.apply(context, FrameLayout(context))
            assertEquals("每日练习", root.findViewById<TextView>(R.id.today_title).text.toString())
            assertEquals(1, root.findViewById<android.widget.LinearLayout>(R.id.today_rows).childCount)
        }
    }

    // 仅在明确要求进行系统通知联调的测试机上写入临时数据。
    private fun requirePreview() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("previewAlerts") == "true")
        assertTrue(ReminderNotifications.canNotify(context))
    }

    @Test fun snoozeAndCompletionAffectOnlyTheCurrentOccurrence() = runBlocking {
        requirePreview()
        val at = now.plusSeconds(4)
        val row = Task(title = "测试 · 每日阅读", createdAt = now, updatedAt = now, plannedStartAt = at,
            repeat = Repeat.daily(), reminderAt = at)
        val id = app.taskRepository.create(row)
        val date = at.atZone(zone).toLocalDate()
        val ref = AlertRef(ReminderKind.TASK, id.toString(), date)
        val prefs = context.getSharedPreferences("alert_queue", 0)
        val key = "snooze/${ref.token}"
        try {
            app.reminderSync.refresh(force = true)
            delay(4300)
            if (!AlarmScheduler.canBeExact(context)) app.reminderSync.refresh()
            awaitResult { notification(ref.token) != null }
            val actions = requireNotNull(notification(ref.token)?.actions)
            assertEquals(listOf("完成", "稍后 10 分钟", "开始专注"), actions.map { it.title.toString() })
            actions[1].actionIntent.send()
            awaitResult { notification(ref.token) == null && prefs.contains(key) }
            assertTrue(prefs.getLong(key, 0) - System.currentTimeMillis() in 580000..600000)
            actions[0].actionIntent.send()
            awaitResult { app.taskRepository.observeAll().first().single { it.id == id }.occurrences[date]?.completedAt != null && !prefs.contains(key) }
            val next = app.reminderRepository.all().first { it.kind == ReminderKind.TASK && it.targetId == id }
            assertEquals(date.plusDays(1), next.triggerAt.atZone(zone).toLocalDate())
        } finally {
            app.taskRepository.delete(id)
            app.reminderSync.refresh(force = true)
        }
    }

    @Test fun countActionAndWidgetReachTargetThenDismiss() = runBlocking {
        requirePreview()
        val row = Habit(name = "测试 · 喝水", recordType = HabitRecordType.COUNT, targetValue = 2.0,
            createdAt = now, reminderMinutesOfDay = 540)
        val id = app.habitRepository.create(row)
        val ref = AlertRef(ReminderKind.HABIT, id.toString(), day)
        try {
            ReminderNotifications.show(context, Alert(ref, now, row.name), data.copy(habits = listOf(row.copy(id = id))))
            awaitResult { notification(ref.token) != null }
            requireNotNull(notification(ref.token)).actions[0].actionIntent.send()
            awaitResult { app.habitRecordRepository.get(id, day)?.value == 1.0 }
            ReminderNotifications.command(context, "widget", ref.token).send()
            awaitResult { app.habitRecordRepository.get(id, day)?.isDone == true && notification(ref.token) == null }
        } finally {
            app.habitRecordRepository.delete(id, day)
            app.habitRepository.delete(id)
            app.reminderSync.refresh(force = true)
        }
    }

    @Test fun taskStartsFocusAndNotificationControlsIt() = runBlocking {
        requirePreview()
        assumeTrue(app.focusRepository.active() == null)
        val row = Task(title = "测试 · 专注", createdAt = now, updatedAt = now, reminderAt = now.plusSeconds(600))
        val id = app.taskRepository.create(row)
        val ref = AlertRef(ReminderKind.TASK, id.toString(), day)
        fun timer() = notification(null, ReminderNotifications.TIMER_ID)
        try {
            ReminderNotifications.show(context, Alert(ref, now, row.title), data.copy(tasks = listOf(row.copy(id = id))))
            awaitResult { notification(ref.token) != null }
            requireNotNull(notification(ref.token)).actions[2].actionIntent.send()
            awaitResult { app.focusRepository.active()?.taskId == id && timer() != null }
            assertTrue(requireNotNull(timer()).extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
            requireNotNull(timer()).actions[0].actionIntent.send()
            awaitResult { timer()?.actions?.first()?.title?.toString() == "继续" }
            assertEquals(FocusStatus.PAUSED, app.focusRepository.active()?.status)
            requireNotNull(timer()).actions[0].actionIntent.send()
            awaitResult { timer()?.actions?.first()?.title?.toString() == "暂停" }
            requireNotNull(timer()).actions[1].actionIntent.send()
            awaitResult { app.focusRepository.active() == null && timer() == null }
        } finally {
            app.focusRepository.active()?.takeIf { it.taskId == id }?.let {
                withContext(Dispatchers.Main) { app.focusTimer.handle("finish", it.id) }
            }
            app.database().openHelper.writableDatabase.execSQL("DELETE FROM focus_sessions WHERE task_id = ?", arrayOf(id))
            app.taskRepository.delete(id)
            app.reminderSync.refresh(force = true)
        }
    }
}
