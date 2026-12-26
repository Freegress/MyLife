package com.mylife.efficiency.domain.reminder

import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.Reminder
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.anchorDate
import com.mylife.efficiency.domain.model.onDate
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 一条"应该存在"的提醒。
 *
 * 只是期望值，落库与排闹钟由 ReminderSync / AlarmScheduler 负责。
 * title 直接取业务对象的标题；通知正文由 Receiver 按 [kind] 组装，
 * 这样本地化文案留在资源里，不散到领域层。
 */
data class PlannedReminder(
    val kind: ReminderKind,
    val targetId: Long,
    val triggerAt: Instant,
    val title: String,
    val repeatsDaily: Boolean = false,
    val minutesOfDay: Int? = null,
    val occurrenceDay: LocalDate? = null,
)

/** 重复提醒向后找下一次的上限，防止规则写错时死循环。 */
internal const val REMINDER_LOOKAHEAD_DAYS = 400L

/**
 * 从任务 / 日程 / 习惯 + 偏好算出"此刻应该排哪些提醒"。
 *
 * 纯函数：同样的输入永远得到同样的输出，方便单测与排查。
 * 所有过期（trigger <= now）的提醒都不返回——过期的提醒没有意义，
 * 让它们留在系统里只会造成"打开 App 突然弹一堆旧通知"。
 */
fun planReminders(
    tasks: List<Task>,
    events: List<ScheduleEntry>,
    habits: List<Habit>,
    settings: AppSettings,
    now: Instant,
    zone: ZoneId,
    finishedHabits: Set<Long> = emptySet(),
): List<PlannedReminder> {
    if (!settings.remindersEnabled) return emptyList()

    val planned = mutableListOf<PlannedReminder>()

    if (settings.taskRemindersEnabled) {
        tasks.forEach { task ->
            val base = task.reminderAt ?: return@forEach
            if (task.isCompleted) return@forEach
            val instance = if (task.repeat.isRepeating) task.nextReminder(now, zone) else task
            val trigger = instance?.reminderAt?.takeIf { it > now } ?: return@forEach
            planned += PlannedReminder(
                kind = ReminderKind.TASK,
                targetId = task.id,
                occurrenceDay = instance.anchorDate(zone),
                triggerAt = trigger,
                title = task.title,
                repeatsDaily = task.repeat.isRepeating,
                minutesOfDay = Reminder.minutesOf(base.atZone(zone).toLocalTime()),
            )
        }
    }

    if (settings.eventRemindersEnabled) {
        events.forEach { entry ->
            val base = entry.reminderAt ?: return@forEach
            // 每周规则约束的是日程开始日，提前提醒可能落在前一天。
            val lead = Duration.between(base, entry.startAt)
            val start = nextTrigger(entry.startAt, entry.repeat, now.plus(lead), zone) ?: return@forEach
            val trigger = start.minus(lead)
            planned += PlannedReminder(
                kind = ReminderKind.EVENT,
                targetId = entry.id,
                occurrenceDay = start.atZone(zone).toLocalDate(),
                triggerAt = trigger,
                title = entry.title,
                repeatsDaily = entry.repeat.isRepeating,
                minutesOfDay = Reminder.minutesOf(base.atZone(zone).toLocalTime()),
            )
        }
    }

    if (settings.habitRemindersEnabled) {
        habits.forEach { habit ->
            val minutes = habit.reminderMinutesOfDay ?: return@forEach
            if (habit.archived) return@forEach
            val trigger = nextDailyTrigger(
                minutesOfDay = minutes,
                repeat = habit.repeat,
                today = maxOf(habit.createdAt.atZone(zone).toLocalDate(),
                    now.atZone(zone).toLocalDate().plusDays(if (habit.id in finishedHabits) 1 else 0)),
                now = now,
                zone = zone,
            ) ?: return@forEach
            planned += PlannedReminder(
                kind = ReminderKind.HABIT,
                targetId = habit.id,
                occurrenceDay = trigger.atZone(zone).toLocalDate(),
                triggerAt = trigger,
                title = habit.name,
                repeatsDaily = true,
                minutesOfDay = minutes,
            )
        }
    }

    return planned.sortedBy { it.triggerAt }
}

/** 按任务发生日检查完成状态。提前提醒可能在前一天，调时后也需要重新排定。 */
private fun Task.nextReminder(now: Instant, zone: ZoneId): Task? {
    val first = anchorDate(zone)
    val leadDays = first.toEpochDay() - requireNotNull(reminderAt).atZone(zone).toLocalDate().toEpochDay()
    val from = maxOf(first, now.atZone(zone).toLocalDate().plusDays(leadDays - 1))
    for (offset in 0L..REMINDER_LOOKAHEAD_DAYS) {
        val instance = onDate(from.plusDays(offset), zone) ?: continue
        if (!instance.isCompleted && instance.reminderAt?.isAfter(now) == true) return instance
    }
    return null
}

/**
 * 一次性提醒只在未来生效；重复提醒从基准时刻往后找第一个符合规则的触发点。
 */
internal fun nextTrigger(
    base: Instant,
    repeat: Repeat,
    now: Instant,
    zone: ZoneId,
): Instant? {
    if (!repeat.isRepeating) return base.takeIf { it.isAfter(now) }
    val localDate = base.atZone(zone).toLocalDate()
    return nextOccurrence(
        baseDate = localDate,
        minutesOfDay = Reminder.minutesOf(base.atZone(zone).toLocalTime()),
        repeat = repeat,
        now = now,
        zone = zone,
    )
}

/** 每天固定时刻的提醒（习惯用），从今天起找第一个符合规则且还没过的触发点。 */
internal fun nextDailyTrigger(
    minutesOfDay: Int,
    repeat: Repeat,
    today: LocalDate,
    now: Instant,
    zone: ZoneId,
): Instant? = nextOccurrence(
    baseDate = today,
    minutesOfDay = minutesOfDay,
    repeat = repeat,
    now = now,
    zone = zone,
)

private fun nextOccurrence(
    baseDate: LocalDate,
    minutesOfDay: Int,
    repeat: Repeat,
    now: Instant,
    zone: ZoneId,
): Instant? {
    var date = maxOf(baseDate, now.atZone(zone).toLocalDate())
    val limit = date.plusDays(REMINDER_LOOKAHEAD_DAYS)
    while (!date.isAfter(limit)) {
        if (repeat.occursOn(date)) {
            val candidate = Reminder.at(date, minutesOfDay, zone)
            if (candidate.isAfter(now)) return candidate
        }
        date = date.plusDays(1)
    }
    return null
}
