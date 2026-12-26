package com.mylife.efficiency.notification

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.Reminder
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.reminder.planReminders
import com.mylife.efficiency.domain.repository.HabitRepository
import com.mylife.efficiency.domain.repository.ReminderRepository
import com.mylife.efficiency.domain.repository.ScheduleRepository
import com.mylife.efficiency.domain.repository.TaskRepository
import com.mylife.efficiency.domain.settings.SettingsRepository
import java.time.Clock
import java.time.Instant

/**
 * 提醒台账的"协调器"：把源数据算成期望清单，再让台账与系统闹钟对齐。
 *
 * 设计要点（见 ADR-038）：
 * - 单向派生：只有这里写 reminders 表，UI 只改任务/日程/习惯上的提醒字段；
 * - 幂等：每次都是"算全量 → 比对 → 补差"，重复执行结果相同；
 * - 重启安全：广播来了直接重算一遍，不需要保存任何中间状态；
 * - 不做精确定时承诺：用 setAndAllowWhileIdle，Doze 下允许延迟。
 */
class ReminderSync(
    private val clock: Clock,
    private val settingsRepository: SettingsRepository,
    private val taskRepository: TaskRepository,
    private val scheduleRepository: ScheduleRepository,
    private val habitRepository: HabitRepository,
    private val reminderRepository: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val scope: CoroutineScope,
) {

    internal data class Snapshot(
        val settings: com.mylife.efficiency.domain.model.AppSettings,
        val tasks: List<Task>,
        val events: List<ScheduleEntry>,
        val habits: List<Habit>,
    )

    /** 持续跟随数据变化自动对齐；进程级只调一次。 */
    fun start() {
        scope.launch {
            combine(
                settingsRepository.settings,
                taskRepository.observeAll(),
                scheduleRepository.observeAll(),
                habitRepository.observeActive(),
            ) { settings, tasks, events, habits ->
                Snapshot(settings, tasks, events, habits)
            }.collectLatest { snapshot ->
                withContext(Dispatchers.IO) { apply(snapshot) }
            }
        }
    }

    /** 供重启广播等一次性场景调用。 */
    fun requestSync() {
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                Snapshot(
                    settings = settingsRepository.settings.first(),
                    tasks = taskRepository.observeAll().first(),
                    events = scheduleRepository.observeAll().first(),
                    habits = habitRepository.observeActive().first(),
                )
            }
            withContext(Dispatchers.IO) { apply(snapshot) }
        }
    }

    /**
     * 期望清单与台账比对，补新增、改变更、删多余。
     *
     * 比较键是 (kind, targetId)，比较内容是触发时间与标题——
     * 只要有一项变了就覆盖重排，不区分"是改了时间还是改了标题"。
     */
    internal suspend fun apply(snapshot: Snapshot) {
        val now = Instant.now(clock)
        val zone = clock.zone
        val planned = planReminders(
            tasks = snapshot.tasks,
            events = snapshot.events,
            habits = snapshot.habits,
            settings = snapshot.settings,
            now = now,
            zone = zone,
        )
        val existing = reminderRepository.all().associateBy { it.kind to it.targetId }
        val plannedKeys = planned.mapTo(mutableSetOf()) { it.kind to it.targetId }

        // 1. 删除：期望里没有的（任务删了、提醒被关掉、已处理完的一次性任务）。
        existing.values
            .filter { (it.kind to it.targetId) !in plannedKeys }
            .forEach { stale ->
                scheduler.cancel(stale)
                reminderRepository.delete(stale.id)
            }

        // 2. 新增 / 更新。
        planned.forEach { wanted ->
            val current = existing[wanted.kind to wanted.targetId]
            if (current != null && current.triggerAt == wanted.triggerAt && current.title == wanted.title) {
                return@forEach
            }
            val row = Reminder(
                id = current?.id ?: 0L,
                kind = wanted.kind,
                targetId = wanted.targetId,
                triggerAt = wanted.triggerAt,
                title = wanted.title,
                body = "",
                enabled = true,
                repeatsDaily = wanted.repeatsDaily,
                minutesOfDay = wanted.minutesOfDay,
            )
            val id = reminderRepository.upsert(row)
            scheduler.schedule(row.copy(id = if (row.id == 0L) id else row.id))
        }
    }
}