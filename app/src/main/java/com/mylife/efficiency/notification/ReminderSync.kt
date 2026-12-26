package com.mylife.efficiency.notification

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.domain.repository.mark
import com.mylife.efficiency.widget.TodayWidget
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 只向系统登记最近一次唤醒，同一时刻的提醒一起派发。所有入口共用串行调度。 */
internal class ReminderSync(
    private val context: Context,
    private val app: AppContainer,
    private val scope: CoroutineScope,
) {
    private val alarm = AlarmScheduler(context)
    private val lock = Mutex()
    private val prefs = context.getSharedPreferences("alert_queue", Context.MODE_PRIVATE)
    private val pendingReminders = MutableStateFlow(false)
    val hasReminders = pendingReminders.asStateFlow()
    private var initialized = false
    private var registered: Instant? = null

    fun start() {
        scope.launch(Dispatchers.IO) {
            // 只订阅数据表失效通知，避免每次打卡都把所有历史记录加载进内存。
            val changes = app.database().invalidationTracker.createFlow(
                "tasks", "task_occurrences", "habits", "habit_records", "schedule_entries", "interval_reminders",
            )
            combine(changes, app.settingsRepository.settings, app.anniversaries.entries) { _, _, _ -> Unit }
                .conflate().collect { refresh() }
        }
    }

    private suspend fun read(): AgendaData {
        val zone = ZoneId.systemDefault()
        val day = app.clock.instant().atZone(zone).toLocalDate()
        return AgendaData(
            app.settingsRepository.settings.first(), app.taskRepository.observeAll().first(),
            app.scheduleRepository.observeAll().first(), app.habitRepository.observeActive().first(),
            app.habitRecordRepository.observeBetween(day.minusDays(1), day).first(),
            app.intervalReminderRepository.all(), app.anniversaries.entries.first(), zone,
        )
    }

    suspend fun refresh(force: Boolean = false, resetTime: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                reconcile(read(), force, resetTime)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("MyLife", "Unable to refresh reminder queue", error)
                initialized = false
                alarm.schedule(AlarmScheduler.NEXT, app.clock.instant().plusSeconds(60))
            }
        }
    }

    private suspend fun reconcile(data: AgendaData, force: Boolean = false, resetTime: Boolean = false) {
        val now = app.clock.instant()
        val day = now.atZone(data.zone).toLocalDate()
        // 游标只覆盖最近一小时，重启或系统延迟时补发仍有效的提醒，避免启动后堆积旧通知。
        val last = Instant.ofEpochMilli(prefs.getLong("through", now.toEpochMilli()))
        val from = if (resetTime || last > now) now else maxOf(last, now.minusSeconds(3600))
        if (!prefs.getBoolean("singleAlarm", false)) {
            alarm.removeLegacy(app.reminderRepository.all(), data.intervals)
            prefs.edit().putBoolean("singleAlarm", true).apply()
        }
        val next = data.upcoming(now)
        pendingReminders.value = next.isNotEmpty()
        val due = if (from < now) data.upcoming(from).filter { it.at <= now }.associateBy { it.ref }.toMutableMap()
            else mutableMapOf()
        val snoozed = mutableListOf<Instant>()
        val edit = prefs.edit()
        for ((key, value) in prefs.all) {
            if (!key.startsWith("snooze/") || value !is Long) continue
            val ref = AlertRef.parse(key.removePrefix("snooze/"))
            val at = Instant.ofEpochMilli(value)
            if (ref == null || !data.valid(ref) || at < now.minusSeconds(3600)) {
                edit.remove(key)
            } else if (at <= now) {
                data.title(ref)?.let { due[ref] = Alert(ref, at, it) }
                edit.remove(key)
            } else {
                snoozed.add(at)
                due.remove(ref)
            }
        }
        val notifications = context.getSystemService(NotificationManager::class.java)
        notifications?.activeNotifications?.filter { it.id == ReminderNotifications.POST_ID }?.forEach { posted ->
            AlertRef.parse(posted.tag)?.let { ref ->
                if (!data.valid(ref) || (ref.kind == ReminderKind.HABIT && ref.day < day)) {
                    ReminderNotifications.cancel(context, ref)
                }
            }
        }
        val wake = listOfNotNull(next.firstOrNull()?.at, snoozed.minOrNull()).minOrNull()
        if (force || !initialized || registered != wake) {
            alarm.schedule(AlarmScheduler.NEXT, wake)
            registered = wake
            initialized = true
        }
        due.values.filter { data.valid(it.ref) }.forEach { ReminderNotifications.show(context, it, data) }
        edit.putLong("through", now.toEpochMilli()).commit()
        syncLedger(next)
        TodayWidget.render(context, data, day)
    }

    private suspend fun syncLedger(next: List<Alert>) {
        val previous = app.reminderRepository.all().associateBy { it.kind to it.targetId }.toMutableMap()
        for (item in next) {
            val plan = item.plan ?: continue
            val old = previous.remove(plan.kind to plan.targetId)
            val current = Reminder(id = old?.id ?: 0, kind = plan.kind, targetId = plan.targetId,
                triggerAt = plan.triggerAt, title = plan.title, repeatsDaily = plan.repeatsDaily,
                minutesOfDay = plan.minutesOfDay)
            if (current != old) app.reminderRepository.upsert(current)
        }
        previous.values.forEach { app.reminderRepository.delete(it.id) }
    }

    suspend fun act(ref: AlertRef, action: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            val data = read()
            val now = app.clock.instant()
            val today = now.atZone(data.zone).toLocalDate()
            val widget = action == "widget"
            if (widget && ref.day != today) {
                TodayWidget.render(context, data, today)
                return@withLock
            }
            if (!widget && !data.valid(ref)) {
                ReminderNotifications.cancel(context, ref)
                return@withLock
            }
            var partial = false
            when (action) {
                "snooze" -> prefs.edit().putLong("snooze/${ref.token}", now.plusSeconds(600).toEpochMilli()).commit()
                "startFocus" -> withContext(Dispatchers.Main.immediate) {
                    app.focusTimer.handle(action, ref.id)
                }
                "complete", "skip", "widget" -> when (ref.kind) {
                    ReminderKind.TASK -> data.task(ref)?.takeUnless { it.isCompleted }?.let {
                        app.taskRepository.mark(it, true, app.clock)
                    }
                    ReminderKind.HABIT -> {
                        val habit = data.habit(ref) ?: return@withLock
                        if (ref.day !in today.minusDays(1)..today) return@withLock
                        val old = data.record(ref)
                        val row = habit.quickRecord(ref.day, old, now, action == "skip") ?: return@withLock
                        app.habitRecordRepository.upsert(row)
                        partial = row.status == HabitStatus.MISSED
                    }
                    else -> return@withLock
                }
                else -> return@withLock
            }
            val updated = read()
            if (partial && !widget) {
                ReminderNotifications.show(context, Alert(ref, now, updated.title(ref).orEmpty()), updated, update = true)
            } else {
                ReminderNotifications.cancel(context, ref)
            }
            reconcile(updated)
        }
    }
}
