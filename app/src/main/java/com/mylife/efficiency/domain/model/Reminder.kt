package com.mylife.efficiency.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** 提醒的来源类型。 */
enum class ReminderKind {
    /** 任务截止提醒 */
    TASK,

    /** 日程开始提醒 */
    EVENT,

    /** 习惯每日提醒 */
    HABIT,

    /**
     * 定时提醒（每隔一段时间提醒一次）。
     *
     * 这一类不走 reminders 台账（它有自己的一张表与一条闹钟链），
     * 只借用这里的枚举来复用通知渠道与 requestCode 算法。
     */
    INTERVAL,
}

/**
 * 一条已经排给系统闹钟的提醒。
 *
 * 这张表是**派生数据**：真正的"要不要提醒"存在任务/日程/习惯自己的字段里
 * （[Task.reminderAt]、[ScheduleEntry.reminderAt]、[Habit.reminderMinutesOfDay]）。
 * 表里只记"当前排了哪一条、什么时候响、通知上写什么"，
 * 重建它不会丢用户意图——ReminderSync 每次都能从源数据重新算出来。
 *
 * [repeatsDaily] 为 true 时表示这条提醒按天滚动（习惯、每天重复的日程）：
 * 响过或过期后由 ReminderSync 按 [minutesOfDay] 推到下一个符合规则的日子。
 */
data class Reminder(
    val id: Long = 0L,
    val kind: ReminderKind,
    val targetId: Long,
    val triggerAt: Instant,
    val title: String,
    val body: String = "",
    val enabled: Boolean = true,
    val repeatsDaily: Boolean = false,
    val minutesOfDay: Int? = null,
) {
    /** 通知的稳定标识：同一目标始终用同一个 requestCode，改时间就是覆盖而不是叠加。 */
    val requestCode: Int
        get() = (targetId % 100_000L).toInt() * 10 + kind.ordinal

    companion object {
        /** 把 LocalTime 折成当天分钟数。 */
        fun minutesOf(time: LocalTime): Int = time.hour * 60 + time.minute

        /** 把当天分钟数还原成 LocalTime。 */
        fun timeOf(minutes: Int): LocalTime =
            LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))

        /** 某个本地日期 + 分钟数对应的时刻。 */
        fun at(date: LocalDate, minutes: Int, zone: java.time.ZoneId): Instant =
            date.atTime(timeOf(minutes)).atZone(zone).toInstant()
    }
}