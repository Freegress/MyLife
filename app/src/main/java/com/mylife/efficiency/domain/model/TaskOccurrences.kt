package com.mylife.efficiency.domain.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TaskOccurrence(val completedAt: Instant? = null, val startAt: Instant? = null)

fun Task.anchorDate(zone: ZoneId): LocalDate = occurrenceDate ?:
    (plannedStartAt ?: dueAt ?: plannedEndAt ?: createdAt).atZone(zone).toLocalDate()

/** 保持时长和提醒提前量。另设的截止期限保持原样。 */
fun Task.movedTo(start: Instant): Task {
    val origin = plannedStartAt ?: dueAt ?: plannedEndAt ?: start
    val shift = Duration.between(origin, start)
    val moveDue = dueAt == origin
    return copy(
        plannedStartAt = start,
        plannedEndAt = plannedEndAt?.plus(shift),
        dueAt = if (moveDue) start else dueAt,
        reminderAt = if (dueAt == null || moveDue) reminderAt?.plus(shift) else reminderAt,
    )
}

/** 先按本地日期展开模板，再套用当天例外。只用于显示，不把展开的对象写回模板。 */
fun Task.onDate(day: LocalDate, zone: ZoneId): Task? {
    val first = anchorDate(zone)
    if (!repeat.isRepeating || occurrenceDate != null) return takeIf { day == first }
    if (day < first || !repeat.occursOn(day)) return null
    val days = day.toEpochDay() - first.toEpochDay()
    val record = occurrences[day]
    val completed = record?.completedAt
    val anchor = plannedStartAt ?: dueAt ?: plannedEndAt ?: createdAt
    val delta = Duration.between(anchor, anchor.atZone(zone).plusDays(days).toInstant())
    val instance = copy(
        occurrenceDate = day,
        status = if (completed != null) TaskStatus.DONE else TaskStatus.TODO,
        completedAt = completed,
        plannedStartAt = plannedStartAt?.plus(delta),
        plannedEndAt = plannedEndAt?.plus(delta),
        dueAt = dueAt?.plus(delta),
        reminderAt = reminderAt?.plus(delta),
        occurrences = emptyMap(),
    )
    return record?.startAt?.let(instance::movedTo) ?: instance
}

fun Task.currentOccurrence(today: LocalDate, zone: ZoneId): Task? {
    if (!repeat.isRepeating) return this
    val first = maxOf(anchorDate(zone), today)
    return (0L..6L).firstNotNullOfOrNull { onDate(first.plusDays(it), zone) }
}

/** 不无限展开重复计划。保留所有实际记录，以及今天或下一次计划。 */
fun Task.agendaInstances(today: LocalDate, zone: ZoneId): List<Task> {
    if (!repeat.isRepeating) return listOf(this)
    val next = currentOccurrence(today, zone)
    return listOfNotNull(next) + occurrences.keys.filter { it != next?.occurrenceDate }
        .mapNotNull { onDate(it, zone) }
}
