package com.mylife.efficiency.ui.screens.tasks

import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.agendaInstances
import com.mylife.efficiency.domain.model.onDate
import com.mylife.efficiency.ui.screens.calendar.weekDaysOf
import com.mylife.efficiency.ui.screens.calendar.weekStartOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

internal fun filteredInstances(
    task: Task,
    filter: TaskFilter,
    today: LocalDate,
    zone: ZoneId,
    firstDay: DayOfWeek = DayOfWeek.MONDAY,
): List<Task> = when (filter) {
    TaskFilter.TODAY -> listOfNotNull(task.onDate(today, zone))
    TaskFilter.WEEK -> weekDaysOf(today, firstDay).mapNotNull { task.onDate(it, zone) }
    TaskFilter.ALL -> task.agendaInstances(today, zone)
    TaskFilter.DONE -> task.agendaInstances(today, zone).filter { it.isCompleted }
    TaskFilter.UNDONE -> task.agendaInstances(today, zone).filterNot { it.isCompleted }
}

internal fun matchesFilter(task: Task, filter: TaskFilter, today: LocalDate, zone: ZoneId): Boolean =
    filteredInstances(task, filter, today, zone).isNotEmpty()

/**
 * "本周"的起点：`today` 所在 ISO 周的周一。
 *
 * 单独暴露成函数是为了让单测能直接断言周界，而不必绕道构造任务。
 */
internal fun weekStart(today: LocalDate): LocalDate =
    weekStartOf(today, DayOfWeek.MONDAY)

/** 顶部"单次任务 / 重复任务"分栏。改口径时同步改 [TaskFilteringTest]。 */
internal fun matchesKind(task: Task, kind: TaskKindTab): Boolean = when (kind) {
    TaskKindTab.SINGLE -> !task.repeat.isRepeating
    TaskKindTab.REPEATING -> task.repeat.isRepeating
}
