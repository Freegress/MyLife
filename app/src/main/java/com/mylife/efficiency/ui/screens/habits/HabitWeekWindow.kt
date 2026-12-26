package com.mylife.efficiency.ui.screens.habits

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import java.time.LocalDate
import java.time.ZoneId

/**
 * 习惯列表右侧一个日期格的显示数据。
 *
 * [enabled] 只由重复计划决定（非计划日不给点），[state] 完全由 [dayStateOf] 给出，
 * 界面不再自己判断"有没有记录 / 算不算达标"，免得和详情页、统计页口径不一致。
 *
 * 公开而不是 internal：它是公开的 [HabitRowState] 的字段类型，Kotlin 不允许
 * 公开声明暴露 internal 类型。
 */
data class HabitDayCell(
    val date: LocalDate,
    val state: HabitDayState,
    val isToday: Boolean,
    /** 这一天在重复计划里，可以点。非计划日不可点。 */
    val enabled: Boolean,
    val recordedValue: Double? = null,
)

/** 习惯列表横滑打卡格的列数：今天 + 往前 29 天。 */
internal const val HABIT_STRIP_DAYS = 30

/**
 * 横滑区的日期列，升序排列，最后一列是 [today]。
 *
 * 表头和各行的格子都从这里取列，保证"第几列是哪一天"只有一个来源。
 */
internal fun habitStripDates(today: LocalDate, days: Int = HABIT_STRIP_DAYS): List<LocalDate> {
    val span = days.coerceAtLeast(1)
    val start = today.minusDays((span - 1).toLong())
    return (0 until span).map { offset -> start.plusDays(offset.toLong()) }
}

/** 这个习惯在 [days] 窗口内每一天的格子数据。 */
internal fun Habit.stripCells(
    records: Map<LocalDate, HabitRecord>,
    today: LocalDate,
    days: Int = HABIT_STRIP_DAYS,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HabitDayCell> = habitStripDates(today, days).map { date ->
    HabitDayCell(
        date = date,
        state = dayStateOf(date, records[date], today, zone),
        isToday = date == today,
        enabled = isScheduledOn(date, zone),
        recordedValue = records[date]?.value,
    )
}

/** 今天在第几个格子上；窗口里没有今天时退回最后一格，界面不至于越界。 */
internal fun List<HabitDayCell>.todayIndex(): Int =
    indexOfFirst { it.isToday }.takeIf { it >= 0 } ?: lastIndex.coerceAtLeast(0)
