package com.mylife.efficiency.ui.util

import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.domain.model.Task
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 草稿和已保存的任务使用同样的日期与时段格式。跨天时不能省略结束日期。 */
internal fun taskTimeLabel(
    task: Task,
    today: LocalDate,
    zone: ZoneId,
): String {
    val start = task.plannedStartAt?.atZone(zone)
    val end = task.plannedEndAt?.atZone(zone)
    val due = task.dueAt?.atZone(zone)
    return taskTimeLabel(
        today, start?.toLocalDate() ?: task.occurrenceDate?.takeIf { due == null && end == null }, start?.toLocalTime(), end?.toLocalDate(), end?.toLocalTime(),
        due?.toLocalDate(), due?.toLocalTime(), task.repeat.kind, task.estimatedMinutes,
    )
}

internal fun taskTimeLabel(
    today: LocalDate,
    start: LocalDate?,
    startTime: LocalTime?,
    end: LocalDate?,
    endTime: LocalTime?,
    due: LocalDate?,
    dueTime: LocalTime?,
    repeat: RepeatKind,
    estimate: Int?,
): String {
    fun stamp(day: LocalDate, time: LocalTime?): String {
        val date = when (day) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            today.minusDays(1) -> "昨天"
            else -> if (day.year == today.year) "${day.monthValue}月${day.dayOfMonth}日" else day.toString()
        }
        return if (time == null) date else date + " " + DateTimeFormat.timeLabel(time)
    }
    val period = when {
        start != null -> stamp(start, startTime) + when {
            end == null -> ""
            end == start && endTime != null -> " – " + DateTimeFormat.timeLabel(endTime)
            else -> " – " + stamp(end, endTime)
        }
        end != null -> stamp(end, endTime) + " 结束"
        due != null -> stamp(due, dueTime) + " 截止"
        estimate != null -> "预计 $estimate 分钟"
        else -> ""
    }
    val frequency = when (repeat) {
        RepeatKind.DAILY -> "每天"
        RepeatKind.WEEKLY -> "每周"
        RepeatKind.NONE -> ""
    }
    return listOf(period, frequency).filter { it.isNotEmpty() }.joinToString(" · ")
}
