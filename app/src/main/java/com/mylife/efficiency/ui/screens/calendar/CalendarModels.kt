package com.mylife.efficiency.ui.screens.calendar

import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskOccurrence
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/*
 * 日历的纯逻辑：视图枚举、块模型、重复展开、重叠布局、月网格、时间校验。
 *
 * 这里全部是能在 JVM 上直接单测的函数（见 CalendarModelsTest），
 * Composable 只负责把算好的结果画出来——与 HomeAggregation / TaskFiltering 同一套约定（ADR-029）。
 */

/** 日历视图。key 是存进偏好里的字符串，改名会丢用户设置，所以显式写死。 */
enum class CalendarView(val key: String) {
    DAY("day"),
    WEEK("week"),
    MONTH("month"),
    ;

    companion object {
        /** 无法识别时回落到周视图：这是产品要求的默认视图。 */
        fun fromKey(key: String?): CalendarView =
            entries.firstOrNull { it.key == key } ?: WEEK
    }
}

/** 时间轴默认可见范围：6:00 到次日 0:00。有更早/更晚的日程时会自动扩展。 */
internal const val CALENDAR_DAY_START_HOUR = 6
internal const val CALENDAR_DAY_END_HOUR = 24

/** 新建日程时默认占用 1 小时；任务缺计划结束时间时按 30 分钟画。 */
internal const val CALENDAR_DEFAULT_EVENT_MINUTES = 60L
internal const val CALENDAR_TASK_FALLBACK_MINUTES = 30L

/** 月视图单元格最多画 3 个色点，多的用 "+N" 表示。 */
internal const val CALENDAR_MONTH_DOTS = 3

/** 日/周视图里一块日程或任务的最小可视化高度（分钟），避免零时长块不可见。 */
internal const val CALENDAR_MIN_BLOCK_MINUTES = 20

/**
 * 时间轴上的一个块。日程与任务都折算成它：
 * 两者在"占用哪段时间"上是同一种视觉对象，但来源不同（eventId / taskId 二选一）。
 */
data class CalendarBlock(
    val key: String,
    val title: String,
    val startAt: Instant,
    val endAt: Instant,
    val allDay: Boolean = false,
    val colorArgb: Long? = null,
    val location: String = "",
    val repeat: Repeat = Repeat.none,
    val eventId: Long? = null,
    val taskId: Long? = null,
    val completed: Boolean = false,
    val occurrences: Map<LocalDate, TaskOccurrence> = emptyMap(),
) {
    val isTask: Boolean get() = taskId != null
}

/** 日程 -> 块。重复规则的展开不在这里做，见 [occurrenceOn]。 */
internal fun scheduleBlock(entry: ScheduleEntry): CalendarBlock = CalendarBlock(
    key = "event-" + entry.id,
    title = entry.title,
    startAt = entry.startAt,
    endAt = entry.endAt,
    allDay = entry.allDay,
    colorArgb = entry.colorArgb,
    location = entry.location,
    repeat = entry.repeat,
    eventId = entry.id,
)

/**
 * 任务 -> 块。没排期的任务不占时间轴（返回 null）。
 * 只有计划开始、没有计划结束的任务按 [CALENDAR_TASK_FALLBACK_MINUTES] 画，
 * 这样"我只知道几点开始"的任务也能出现在日历上，而不是被默默丢掉。
 */
internal fun taskBlock(task: Task): CalendarBlock? {
    val start = task.plannedStartAt ?: return null
    val end = task.plannedEndAt ?: start.plusSeconds(CALENDAR_TASK_FALLBACK_MINUTES * 60)
    return CalendarBlock(
        key = "task-" + task.id,
        title = task.title,
        startAt = start,
        endAt = if (end.isAfter(start)) end else start.plusSeconds(CALENDAR_TASK_FALLBACK_MINUTES * 60),
        allDay = false,
        colorArgb = null,
        repeat = task.repeat,
        taskId = task.id,
        completed = task.isCompleted,
        occurrences = task.occurrences,
    )
}

/**
 * 把块折算到 [day] 那一天的实例。
 *
 * - 非重复块：原样返回，跨天由调用方的区间重叠判断处理（22:00→次日 02:00 两天都会出现）。
 * - 重复块：只在 [Repeat.occursOn] 为真的日子生成，时刻沿用首次的时间，时长保持不变；
 *   开始日之前的日期不生成实例（不追溯历史）。
 */
internal fun CalendarBlock.occurrenceOn(day: LocalDate, zone: ZoneId): CalendarBlock? {
    if (!repeat.isRepeating) return this
    val origin = startAt.atZone(zone)
    val originDate = origin.toLocalDate()
    if (day.isBefore(originDate)) return null
    if (!repeat.occursOn(day)) return null
    val start = occurrences[day]?.startAt ?: LocalDateTime.of(day, origin.toLocalTime()).atZone(zone).toInstant()
    val duration = Duration.between(startAt, endAt)
    return copy(startAt = start, endAt = start.plus(duration), completed = occurrences[day]?.completedAt != null)
}

/** 一天的起止时刻。用 atStartOfDay(zone) 而不是 00:00 硬算，夏令时切换日才不会错一小时。 */
internal fun dayStartOf(day: LocalDate, zone: ZoneId): Instant = day.atStartOfDay(zone).toInstant()

internal fun CalendarBlock.overlaps(from: Instant, to: Instant): Boolean =
    endAt.isAfter(from) && startAt.isBefore(to)

/** 时间轴上一块布局好的对象：列号与列数用于并排显示重叠日程。 */
data class TimedBlock(
    val block: CalendarBlock,
    val startMinute: Int,
    val endMinute: Int,
    val column: Int,
    val columnCount: Int,
)

/** 某一天的完整布局。 */
data class DayLayout(
    val allDay: List<CalendarBlock> = emptyList(),
    val timed: List<TimedBlock> = emptyList(),
    val startHour: Int = CALENDAR_DAY_START_HOUR,
    val endHour: Int = CALENDAR_DAY_END_HOUR,
) {
    val isEmpty: Boolean get() = allDay.isEmpty() && timed.isEmpty()
    val hourCount: Int get() = endHour - startHour
}

/**
 * 计算某一天的时间轴布局。
 *
 * 重叠处理：先把互相重叠的块聚成簇（相邻不算重叠，22:00 结束与 22:00 开始可以共用一列），
 * 簇内贪心分列——每块放进第一条"已经空出来"的列，簇的列数就是并排宽度。
 */
internal fun buildDayLayout(
    blocks: List<CalendarBlock>,
    day: LocalDate,
    zone: ZoneId,
): DayLayout {
    val from = dayStartOf(day, zone)
    val to = dayStartOf(day.plusDays(1), zone)
    val occurrences = blocks
        .mapNotNull { it.occurrenceOn(day, zone) }
        .filter { it.overlaps(from, to) }

    val allDay = occurrences.filter { it.allDay }.sortedBy { it.startAt }
    val timed = occurrences.filterNot { it.allDay }

    val raw = timed.map { block ->
        val startMinute = Duration.between(from, block.startAt).toMinutes().toInt().coerceIn(0, 24 * 60)
        val rawEnd = Duration.between(from, block.endAt).toMinutes().toInt().coerceIn(0, 24 * 60)
        val endMinute = maxOf(rawEnd, startMinute + CALENDAR_MIN_BLOCK_MINUTES).coerceAtMost(24 * 60)
        Triple(block, startMinute, endMinute)
    }.sortedWith(compareBy({ it.second }, { -it.third }))

    val laidOut = mutableListOf<TimedBlock>()
    var index = 0
    while (index < raw.size) {
        // 切出一个重叠簇：簇内任意两块之间通过重叠关系连成一片。
        var clusterEnd = raw[index].third
        val cluster = mutableListOf(raw[index])
        var next = index + 1
        while (next < raw.size && raw[next].second < clusterEnd) {
            cluster += raw[next]
            clusterEnd = maxOf(clusterEnd, raw[next].third)
            next++
        }

        val columnEnds = mutableListOf<Int>()
        val placed = mutableListOf<Triple<CalendarBlock, Int, Int>>()
        val columnOf = mutableMapOf<String, Int>()
        cluster.forEach { (block, start, end) ->
            var column = columnEnds.indexOfFirst { it <= start }
            if (column < 0) {
                columnEnds += end
                column = columnEnds.lastIndex
            } else {
                columnEnds[column] = end
            }
            columnOf[block.key] = column
            placed += Triple(block, start, end)
        }
        val columnCount = columnEnds.size.coerceAtLeast(1)
        placed.forEach { (block, start, end) ->
            laidOut += TimedBlock(
                block = block,
                startMinute = start,
                endMinute = end,
                column = columnOf[block.key] ?: 0,
                columnCount = columnCount,
            )
        }

        index = next
    }

    val firstMinute = raw.minOfOrNull { it.second }
    val lastMinute = raw.maxOfOrNull { it.third }
    val startHour = if (firstMinute == null) {
        CALENDAR_DAY_START_HOUR
    } else {
        minOf(CALENDAR_DAY_START_HOUR, firstMinute / 60).coerceAtLeast(0)
    }
    val endHour = if (lastMinute == null) {
        CALENDAR_DAY_END_HOUR
    } else {
        maxOf(CALENDAR_DAY_END_HOUR, (lastMinute + 59) / 60).coerceAtMost(24)
    }

    return DayLayout(
        allDay = allDay,
        timed = laidOut,
        startHour = startHour,
        endHour = maxOf(endHour, startHour + 1),
    )
}

/**
 * 一天里最多有几列。
 *
 * 空布局返回 1——[buildDayLayout] 在没有块时也给不出 columnCount，
 * 直接对它做 `!!` 会 NPE 崩在绘制阶段（bug-006），所以这里兜住。
 */
internal fun columnSlots(timed: List<TimedBlock>): Int =
    timed.maxOfOrNull { it.columnCount }?.coerceAtLeast(1) ?: 1
/** 当前时间线在网格里的偏移（分钟）；不在今天或不在可见范围时返回 null。 */
internal fun nowOffsetMinutes(
    layout: DayLayout,
    day: LocalDate,
    now: Instant,
    zone: ZoneId,
): Int? {
    val zoned = now.atZone(zone)
    if (zoned.toLocalDate() != day) return null
    val minute = zoned.hour * 60 + zoned.minute
    if (minute < layout.startHour * 60 || minute > layout.endHour * 60) return null
    return minute
}

/** 周起始日。用取模而不是 when 分支，startOfWeek 换成周日也不用改这里。 */
internal fun weekStartOf(anchor: LocalDate, startOfWeek: DayOfWeek): LocalDate {
    val delta = ((anchor.dayOfWeek.value - startOfWeek.value) + 7) % 7
    return anchor.minusDays(delta.toLong())
}

internal fun weekDaysOf(anchor: LocalDate, startOfWeek: DayOfWeek): List<LocalDate> {
    val start = weekStartOf(anchor, startOfWeek)
    return (0L until 7L).map { start.plusDays(it) }
}

/** 月网格：首行左侧补空、末尾补齐到 7 的整数倍。返回 null 表示格子属于上/下个月。 */
internal fun monthGridOf(month: YearMonth, startOfWeek: DayOfWeek): List<LocalDate?> {
    val first = month.atDay(1)
    val leading = ((first.dayOfWeek.value - startOfWeek.value) + 7) % 7
    val cells = MutableList<LocalDate?>(leading) { null }
    for (day in 1..month.lengthOfMonth()) {
        cells += month.atDay(day)
    }
    while (cells.size % 7 != 0) {
        cells += null
    }
    return cells
}

/** 月视图单元格上要画的东西。 */
data class MonthCellBlocks(
    val dots: List<Long?> = emptyList(),
    val more: Int = 0,
    val total: Int = 0,
)

/** 汇总某天在月视图里要显示的色点（最多 3 个）。 */
internal fun monthCellBlocks(
    blocks: List<CalendarBlock>,
    day: LocalDate,
    zone: ZoneId,
): MonthCellBlocks {
    val from = dayStartOf(day, zone)
    val to = dayStartOf(day.plusDays(1), zone)
    val occurrences = blocks
        .mapNotNull { it.occurrenceOn(day, zone) }
        .filter { it.overlaps(from, to) }
    if (occurrences.isEmpty()) return MonthCellBlocks()
    val dots = occurrences.take(CALENDAR_MONTH_DOTS).map { it.colorArgb }
    return MonthCellBlocks(
        dots = dots,
        more = (occurrences.size - dots.size).coerceAtLeast(0),
        total = occurrences.size,
    )
}

/**
 * 时间区间校验。返回 true 表示有错。
 *
 * 约束：
 * - 结束必须晚于开始（零时长日程在时间轴上画不出来，也说明填错了）；
 * - 全天日程允许"当天 00:00 → 当天 23:59"，但结束不得早于开始当天的 00:00。
 */
internal fun invalidEventRange(
    startAt: Instant,
    endAt: Instant,
    allDay: Boolean,
    zone: ZoneId,
): Boolean {
    if (!endAt.isAfter(startAt)) return true
    if (!allDay) return false
    val startDate = startAt.atZone(zone).toLocalDate()
    val endDate = endAt.atZone(zone).toLocalDate()
    return endDate.isBefore(startDate)
}

/** 全天日程的存储区间：开始日 00:00 到结束日 23:59（含当天），跨天时 endDate 就是最后一天。 */
internal fun allDayStartOf(day: LocalDate, zone: ZoneId): Instant = dayStartOf(day, zone)

internal fun allDayEndOf(day: LocalDate, zone: ZoneId): Instant =
    LocalDateTime.of(day, LocalTime.of(23, 59)).atZone(zone).toInstant()

/** 新建日程时点 FAB 的默认起点：优先"下一个整点"，避免一打开就落在过去。 */
internal fun defaultEventStart(anchor: LocalDate, now: Instant, zone: ZoneId): Instant {
    val zoned = now.atZone(zone)
    val today = zoned.toLocalDate()
    if (anchor.isAfter(today)) {
        return LocalDateTime.of(anchor, LocalTime.of(9, 0)).atZone(zone).toInstant()
    }
    if (anchor.isBefore(today)) {
        return LocalDateTime.of(anchor, LocalTime.of(9, 0)).atZone(zone).toInstant()
    }
    val next = zoned.withMinute(0).withSecond(0).withNano(0).plusHours(1)
    return next.toInstant()
}

/** 一小时标题文案：把 Instant 折成本地时刻。 */
internal fun hourLabel(hour: Int): String = "%02d:00".format(hour)
