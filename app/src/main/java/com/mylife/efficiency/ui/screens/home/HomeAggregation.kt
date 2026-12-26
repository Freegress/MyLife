package com.mylife.efficiency.ui.screens.home

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.anchorDate
import com.mylife.efficiency.domain.model.onDate
import com.mylife.efficiency.domain.model.agendaInstances
import com.mylife.efficiency.ui.screens.habits.HabitDayState
import com.mylife.efficiency.ui.screens.habits.dayStateOf
import com.mylife.efficiency.ui.screens.habits.isScheduledOn
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

import com.mylife.efficiency.ui.screens.calendar.weekStartOf
import com.mylife.efficiency.ui.screens.calendar.weekDaysOf
import com.mylife.efficiency.ui.screens.tasks.TaskFilter
import java.time.DayOfWeek
import java.time.YearMonth

/** 列表条目的三种来源：任务、习惯、日程。标签颜色与图标都按它分。 */
internal enum class HomeEntryKind { TASK, HABIT, EVENT }

/**
 * 某一天列表里的一行。
 *
 * 三件事被拉平成同一个类型：日期条、勾选、打点都只关心"有没有、完没完"，
 * 不必分别为任务/习惯/日程写三套判断。
 */
internal sealed interface HomeDayEntry {
    val kind: HomeEntryKind

    /** 已经完成（日程永远不算完成，它只是占用时间）。 */
    val done: Boolean

    /** 时间轴上的提醒标记。 */
    val hasReminder: Boolean

    /** 已折算到当天的开始时刻；没有明确时刻的任务为 null。 */
    val startAt: Instant?

    /** 所属分类，用来在次级信息里显示分类名。 */
    val categoryId: Long?

    /**
     * 没有 [startAt] 时的分组：0=有时刻，1=无时刻任务，2=习惯。
     *
     * 用分组而不是单一数值，是为了避免"任务优先级"和"习惯排序值"两条无关的
     * 数值序列在同一天里互相插队。
     */
    val group: Int

    /** 同组内的次序：任务用优先级（越紧急越小），习惯用 sortOrder。 */
    val orderKey: Int

    /** LazyColumn 的稳定 key，也方便测试直接断言顺序。 */
    val key: String
}

internal data class HomeTaskEntry(val task: Task) : HomeDayEntry {
    override val kind: HomeEntryKind = HomeEntryKind.TASK
    override val done: Boolean get() = task.isCompleted
    override val hasReminder: Boolean get() = task.reminderAt != null
    override val startAt: Instant? get() = task.plannedStartAt ?: task.dueAt ?: task.plannedEndAt
    override val categoryId: Long? get() = task.categoryId
    override val group: Int get() = if (startAt != null) 0 else 1
    override val orderKey: Int get() = -task.priority.rank
    override val key: String get() = "task-" + task.id
}

internal data class HomeHabitEntry(
    val habit: Habit,
    val record: HabitRecord?,
    val state: HabitDayState,
    override val startAt: Instant? = null,
) : HomeDayEntry {
    override val kind: HomeEntryKind = HomeEntryKind.HABIT
    override val done: Boolean get() = state == HabitDayState.ACHIEVED
    override val hasReminder: Boolean get() = habit.reminderMinutesOfDay != null
    override val categoryId: Long? get() = habit.categoryId
    override val group: Int get() = if (startAt != null) 0 else 2
    override val orderKey: Int get() = habit.sortOrder
    override val key: String get() = "habit-" + habit.id
}

internal data class HomeEventEntry(
    val event: ScheduleEntry,
    /** 已折算到当天：重复日程在这一天的时间是"首次的时间 + 这一天的日期"。 */
    override val startAt: Instant,
    val endAt: Instant,
) : HomeDayEntry {
    override val kind: HomeEntryKind = HomeEntryKind.EVENT
    override val done: Boolean get() = false
    override val hasReminder: Boolean get() = event.reminderAt != null
    override val categoryId: Long? get() = event.categoryId
    override val group: Int get() = 0
    override val orderKey: Int get() = 0
    override val key: String get() = "event-" + event.id + "-" + startAt.epochSecond
}

/** 时间轴保留已完成条目的原位置，勾选后不会跳到最后。 */
private val HOME_ENTRY_ORDER: Comparator<HomeDayEntry> =
    compareBy<HomeDayEntry> { it.group }
        .thenBy { it.startAt ?: Instant.MAX }
        .thenBy { it.orderKey }
        .thenBy { it.key }

/** 补齐月头、月尾的完整周，跨月日期也可以选取。 */
internal fun homeDateRange(anchor: LocalDate, firstDay: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate> {
    val month = YearMonth.from(anchor)
    val first = weekStartOf(month.atDay(1), firstDay)
    val end = weekStartOf(month.atEndOfMonth(), firstDay).plusWeeks(1)
    return List((end.toEpochDay() - first.toEpochDay()).toInt()) { first.plusDays(it.toLong()) }
}

internal fun agendaDates(
    selected: LocalDate,
    today: LocalDate,
    firstDay: DayOfWeek,
    filter: TaskFilter?,
    available: Set<LocalDate>,
): List<LocalDate> = when (filter) {
    TaskFilter.TODAY -> listOf(today)
    TaskFilter.WEEK -> weekDaysOf(today, firstDay)
    null -> listOf(selected)
    else -> available.filter { it >= today }.sorted() + available.filter { it < today }.sortedDescending()
}

internal fun applyHomeFilter(entries: List<HomeDayEntry>, filter: TaskFilter?): List<HomeDayEntry> =
    when (filter) {
        TaskFilter.DONE -> entries.filter { it.done }
        TaskFilter.UNDONE -> entries.filterNot { it.done }
        else -> entries
    }

/**
 * 某一天的全部条目：任务 + 习惯 + 日程，已排好序。
 *
 * 纯函数：所有"跨天/重复/是否在计划内"的判断都在这里做完，
 * 界面只负责画，测试也只测这一个入口。
 */
internal fun homeDayEntries(
    date: LocalDate,
    tasks: List<Task>,
    habits: List<Habit>,
    habitRecords: List<HabitRecord>,
    events: List<ScheduleEntry>,
    today: LocalDate,
    zone: ZoneId,
): List<HomeDayEntry> {
    val recordsOfDay = habitRecords.filter { it.date == date }.associateBy { it.habitId }

    val taskEntries = tasks
        .mapNotNull { it.onDate(date, zone) }
        .map { HomeTaskEntry(it) }

    val habitEntries = habits
        .filter { !it.archived && it.isScheduledOn(date, zone) }
        .map { it.entry(date, recordsOfDay[it.id], today, zone) }

    val eventEntries = events.mapNotNull { event ->
        val span = event.spanOn(date, zone) ?: return@mapNotNull null
        HomeEventEntry(event = event, startAt = span.first, endAt = span.second)
    }

    return (taskEntries + habitEntries + eventEntries).sortedWith(HOME_ENTRY_ORDER)
}

/** 跨日期筛选只列真实安排和实际记录，避免重复规则无限展开。 */
internal fun allAgendaEntries(
    tasks: List<Task>,
    habits: List<Habit>,
    records: List<HabitRecord>,
    events: List<ScheduleEntry>,
    today: LocalDate,
    zone: ZoneId,
): Map<LocalDate, List<HomeDayEntry>> {
    val byDay = mutableMapOf<LocalDate, MutableList<HomeDayEntry>>()
    fun add(day: LocalDate, entry: HomeDayEntry) {
        byDay.getOrPut(day) { mutableListOf() }.add(entry)
    }
    tasks.forEach { template ->
        template.agendaInstances(today, zone).forEach { add(it.anchorDate(zone), HomeTaskEntry(it)) }
    }
    val byHabit = records.groupBy { it.habitId }
    habits.filterNot { it.archived }.forEach { habit ->
        val history = byHabit[habit.id].orEmpty().associateBy { it.date }
        val next = (0L..6L).map { today.plusDays(it) }.firstOrNull { habit.isScheduledOn(it, zone) }
        (history.keys + listOfNotNull(next)).forEach { day ->
            if (habit.isScheduledOn(day, zone)) add(day, habit.entry(day, history[day], today, zone))
        }
    }
    events.forEach { event ->
        val first = event.startAt.atZone(zone).toLocalDate()
        val day = if (event.repeat.isRepeating) (0L..6L).map { maxOf(first, today).plusDays(it) }
            .firstOrNull { event.repeat.occursOn(it) } ?: return@forEach else first
        event.spanOn(day, zone)?.let { add(day, HomeEventEntry(event, it.first, it.second)) }
    }
    return byDay.mapValues { it.value.sortedWith(HOME_ENTRY_ORDER) }
}

private fun Habit.entry(day: LocalDate, record: HabitRecord?, today: LocalDate, zone: ZoneId): HomeHabitEntry {
    val reminder = reminderMinutesOfDay?.let { day.atTime(it / 60, it % 60).atZone(zone).toInstant() }
    return HomeHabitEntry(this, record, dayStateOf(day, record, today, zone), reminder)
}

/**
 * 日程折算到 [date] 这一天的起止时刻；这天没有它就返回 null。
 *
 * - 重复日程：只在 [com.mylife.efficiency.domain.model.Repeat.occursOn] 命中的日子出现，
 *   时刻沿用首次的时间（与日历页的 [com.mylife.efficiency.ui.screens.calendar.CalendarBlock.occurrenceOn]
 *   同一套口径），且不追溯开始日之前。
 * - 普通日程：按区间重叠判断，22:00→次日 02:00 两天都出现；
 *   零长度日程按开始时刻归日，否则它会在任何一天都不出现。
 */
private fun ScheduleEntry.spanOn(date: LocalDate, zone: ZoneId): Pair<Instant, Instant>? {
    if (repeat.isRepeating) {
        val origin = startAt.atZone(zone)
        if (date.isBefore(origin.toLocalDate())) return null
        if (!repeat.occursOn(date)) return null
        val start = LocalDateTime.of(date, origin.toLocalTime()).atZone(zone).toInstant()
        return start to start.plus(Duration.between(startAt, endAt))
    }

    val dayStart = date.atStartOfDay(zone).toInstant()
    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
    val startsToday = !startAt.isBefore(dayStart) && startAt.isBefore(dayEnd)
    val overlaps = if (endAt.isAfter(startAt)) {
        startAt.isBefore(dayEnd) && endAt.isAfter(dayStart)
    } else {
        startsToday
    }
    return if (overlaps) startAt to endAt else null
}
