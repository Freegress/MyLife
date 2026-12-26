package com.mylife.efficiency.ui.screens.calendar

import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * 日历纯逻辑的单测。
 *
 * 覆盖重点是"错一天/错一格"这类肉眼很难发现的问题：周起始、月网格补空、
 * 重复展开、重叠分列、时间轴范围、区间校验。
 */
class CalendarModelsTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Instant =
        LocalDateTime.of(day, LocalTime.of(hour, minute)).atZone(zone).toInstant()

    private val day: LocalDate = LocalDate.of(2026, 10, 28) // 周三

    private fun block(
        key: String,
        startHour: Int,
        endHour: Int,
        day: LocalDate = this.day,
        startMinute: Int = 0,
        endMinute: Int = 0,
        allDay: Boolean = false,
        repeat: Repeat = Repeat.none,
        colorArgb: Long? = null,
    ) = CalendarBlock(
        key = key,
        title = key,
        startAt = at(day, startHour, startMinute),
        endAt = at(day, endHour, endMinute),
        allDay = allDay,
        colorArgb = colorArgb,
        repeat = repeat,
    )

    // ---- 视图枚举 ----

    @Test
    fun `fromKey 认识三个视图的 key`() {
        assertEquals(CalendarView.DAY, CalendarView.fromKey("day"))
        assertEquals(CalendarView.WEEK, CalendarView.fromKey("week"))
        assertEquals(CalendarView.MONTH, CalendarView.fromKey("month"))
    }

    @Test
    fun `fromKey 对未知值与 null 回落到周视图`() {
        assertEquals(CalendarView.WEEK, CalendarView.fromKey(null))
        assertEquals(CalendarView.WEEK, CalendarView.fromKey(""))
        assertEquals(CalendarView.WEEK, CalendarView.fromKey("quarter"))
    }

    // ---- 块构造 ----

    @Test
    fun `没有计划开始的任务不进入日历`() {
        val task = Task(
            id = 7L,
            title = "写周报",
            createdAt = at(day, 9),
            updatedAt = at(day, 9),
        )
        assertNull(taskBlock(task))
    }

    @Test
    fun `只有开始没有结束的任务按默认时长补齐`() {
        val task = Task(
            id = 7L,
            title = "写周报",
            createdAt = at(day, 9),
            updatedAt = at(day, 9),
            plannedStartAt = at(day, 14),
        )
        val block = taskBlock(task)
        assertNotNull(block)
        requireNotNull(block)
        assertEquals("task-7", block.key)
        assertTrue(block.isTask)
        assertEquals(
            CALENDAR_TASK_FALLBACK_MINUTES,
            (block.endAt.epochSecond - block.startAt.epochSecond) / 60,
        )
    }

    @Test
    fun `结束早于开始的任务块仍然可见`() {
        val task = Task(
            id = 8L,
            title = "坏数据",
            createdAt = at(day, 9),
            updatedAt = at(day, 9),
            plannedStartAt = at(day, 14),
            plannedEndAt = at(day, 13),
        )
        val block = requireNotNull(taskBlock(task))
        assertTrue(block.endAt.isAfter(block.startAt))
    }

    // ---- 重复展开 ----

    @Test
    fun `非重复块原样返回`() {
        val source = block("a", 9, 10)
        val occurrence = requireNotNull(source.occurrenceOn(day.plusDays(3), zone))
        assertEquals(source.startAt, occurrence.startAt)
        assertEquals(source.endAt, occurrence.endAt)
    }

    @Test
    fun `每天重复的块在开始日之后每天都有实例`() {
        val source = block("daily", 9, 10, repeat = Repeat.daily())
        val occurrence = requireNotNull(source.occurrenceOn(day.plusDays(2), zone))
        assertEquals(at(day.plusDays(2), 9), occurrence.startAt)
        assertEquals(at(day.plusDays(2), 10), occurrence.endAt)
    }

    @Test
    fun `重复块不在开始日之前生成实例`() {
        val source = block("daily", 9, 10, repeat = Repeat.daily())
        assertNull(source.occurrenceOn(day.minusDays(1), zone))
    }

    @Test
    fun `每周重复只在选中的星期生成实例`() {
        val source = block("weekly", 20, 21, repeat = Repeat.weekly(DayOfWeek.WEDNESDAY))
        assertNotNull(source.occurrenceOn(day, zone)) // 当天就是周三
        assertNull(source.occurrenceOn(day.plusDays(1), zone))
        assertNotNull(source.occurrenceOn(day.plusDays(7), zone))
    }

    @Test
    fun `跨天的重复块保持原时长`() {
        val source = CalendarBlock(
            key = "night",
            title = "夜班",
            startAt = at(day, 22),
            endAt = at(day.plusDays(1), 2),
            repeat = Repeat.daily(),
        )
        val occurrence = requireNotNull(source.occurrenceOn(day.plusDays(1), zone))
        assertEquals(at(day.plusDays(1), 22), occurrence.startAt)
        assertEquals(at(day.plusDays(2), 2), occurrence.endAt)
    }

    // ---- 日布局：重叠与分列 ----

    @Test
    fun `没有重叠时每块各占一列`() {
        val layout = buildDayLayout(
            listOf(block("a", 9, 10), block("b", 11, 12)),
            day,
            zone,
        )
        assertEquals(2, layout.timed.size)
        assertTrue(layout.timed.all { it.column == 0 && it.columnCount == 1 })
    }

    @Test
    fun `两块重叠时并排两列`() {
        val layout = buildDayLayout(
            listOf(block("a", 9, 11), block("b", 10, 12)),
            day,
            zone,
        )
        assertEquals(2, layout.timed.size)
        assertTrue(layout.timed.all { it.columnCount == 2 })
        assertEquals(setOf(0, 1), layout.timed.map { it.column }.toSet())
    }

    @Test
    fun `首尾相接不算重叠`() {
        val layout = buildDayLayout(
            listOf(block("a", 9, 10), block("b", 10, 11)),
            day,
            zone,
        )
        assertTrue(layout.timed.all { it.columnCount == 1 })
    }

    @Test
    fun `三块互相重叠时分成三列`() {
        val layout = buildDayLayout(
            listOf(block("a", 9, 12), block("b", 9, 12), block("c", 9, 12)),
            day,
            zone,
        )
        assertEquals(3, layout.timed.map { it.column }.toSet().size)
        assertTrue(layout.timed.all { it.columnCount == 3 })
    }

    @Test
    fun `零时长块按最小高度展开`() {
        val layout = buildDayLayout(listOf(block("a", 9, 9)), day, zone)
        val timed = layout.timed.single()
        assertEquals(CALENDAR_MIN_BLOCK_MINUTES, timed.endMinute - timed.startMinute)
    }

    // ---- 日布局：时间轴范围 ----

    @Test
    fun `没有日程时时间轴保持默认范围`() {
        val layout = buildDayLayout(emptyList(), day, zone)
        assertTrue(layout.isEmpty)
        assertEquals(CALENDAR_DAY_START_HOUR, layout.startHour)
        assertEquals(CALENDAR_DAY_END_HOUR, layout.endHour)
        assertEquals(18, layout.hourCount)
    }

    @Test
    fun `凌晨日程把时间轴起点提前`() {
        val layout = buildDayLayout(listOf(block("early", 3, 4)), day, zone)
        assertEquals(3, layout.startHour)
    }

    @Test
    fun `全天日程只进全天区不占时间轴`() {
        val layout = buildDayLayout(listOf(block("holiday", 0, 23, allDay = true)), day, zone)
        assertEquals(1, layout.allDay.size)
        assertTrue(layout.timed.isEmpty())
    }

    @Test
    fun `跨天块在两天都出现并各自裁到当天`() {
        val night = CalendarBlock(
            key = "night",
            title = "夜班",
            startAt = at(day, 22),
            endAt = at(day.plusDays(1), 2),
        )
        val firstDay = buildDayLayout(listOf(night), day, zone).timed.single()
        assertEquals(22 * 60, firstDay.startMinute)
        assertEquals(24 * 60, firstDay.endMinute)

        val secondDay = buildDayLayout(listOf(night), day.plusDays(1), zone).timed.single()
        assertEquals(0, secondDay.startMinute)
        assertEquals(2 * 60, secondDay.endMinute)
    }

    @Test
    fun `完全在其他日子的块不进这一天的布局`() {
        val layout = buildDayLayout(listOf(block("tomorrow", 9, 10, day = day.plusDays(1))), day, zone)
        assertTrue(layout.isEmpty)
    }

    // ---- 并排列数 ----

    @Test
    fun `空布局的列数是 1 而不是崩`() {
        val layout = buildDayLayout(emptyList(), day, zone)
        assertTrue(layout.timed.isEmpty())
        assertEquals(1, columnSlots(layout.timed))
    }

    @Test
    fun `列数取所有块里最大的 columnCount`() {
        val layout = buildDayLayout(
            listOf(block("a", 9, 12), block("b", 9, 12), block("c", 9, 12)),
            day,
            zone,
        )
        assertEquals(3, columnSlots(layout.timed))
    }
    // ---- 当前时间线 ----

    @Test
    fun `当前时间线只在当天且在可见范围内给出偏移`() {
        val layout = buildDayLayout(listOf(block("a", 9, 10)), day, zone)
        assertEquals(9 * 60 + 30, nowOffsetMinutes(layout, day, at(day, 9, 30), zone))
        assertNull(nowOffsetMinutes(layout, day.plusDays(1), at(day, 9, 30), zone))
    }

    @Test
    fun `当前时间线超出可见范围时返回空`() {
        val layout = buildDayLayout(listOf(block("a", 9, 10)), day, zone)
        assertNull(nowOffsetMinutes(layout, day, at(day, 2), zone))
    }

    // ---- 周与月 ----

    @Test
    fun `周起始按周一计算`() {
        assertEquals(LocalDate.of(2026, 10, 26), weekStartOf(day, DayOfWeek.MONDAY))
        assertEquals(7, weekDaysOf(day, DayOfWeek.MONDAY).size)
    }

    @Test
    fun `周起始换成周日也对`() {
        // 2026-10-28 是周三，按周日开头时本周从 10-25 开始
        assertEquals(LocalDate.of(2026, 10, 25), weekStartOf(day, DayOfWeek.SUNDAY))
    }

    @Test
    fun `月网格左侧按起始日补空且总格数是七的倍数`() {
        val month = YearMonth.of(2026, 10)
        val cells = monthGridOf(month, DayOfWeek.MONDAY)
        assertEquals(0, cells.size % 7)
        // 2026-10-01 是周四，周一开头需要补三格
        assertNull(cells[0])
        assertNull(cells[1])
        assertNull(cells[2])
        assertEquals(LocalDate.of(2026, 10, 1), cells[3])
        assertEquals(31, cells.filterNotNull().size)
    }

    @Test
    fun `月网格格子上的色点最多三个`() {
        val blocks = (1..5).map { block("e$it", 9 + it, 10 + it, colorArgb = 0xFF000000L + it) }
        val cell = monthCellBlocks(blocks, day, zone)
        assertEquals(CALENDAR_MONTH_DOTS, cell.dots.size)
        assertEquals(2, cell.more)
        assertEquals(5, cell.total)
    }

    @Test
    fun `空日子的月格没有色点`() {
        val cell = monthCellBlocks(listOf(block("a", 9, 10)), day.plusDays(1), zone)
        assertEquals(0, cell.total)
        assertTrue(cell.dots.isEmpty())
    }

    // ---- 时间校验 ----

    @Test
    fun `结束早于开始是无效区间`() {
        assertTrue(invalidEventRange(at(day, 11), at(day, 10), allDay = false, zone = zone))
    }

    @Test
    fun `零时长是无效区间`() {
        assertTrue(invalidEventRange(at(day, 10), at(day, 10), allDay = false, zone = zone))
    }

    @Test
    fun `正常区间有效`() {
        assertFalse(invalidEventRange(at(day, 10), at(day, 11), allDay = false, zone = zone))
    }

    @Test
    fun `全天日程允许当天零点到二十三点五十九`() {
        val start = allDayStartOf(day, zone)
        val end = allDayEndOf(day, zone)
        assertFalse(invalidEventRange(start, end, allDay = true, zone = zone))
    }

    @Test
    fun `全天日程的结束日早于开始日仍然无效`() {
        assertTrue(
            invalidEventRange(
                allDayStartOf(day, zone),
                allDayEndOf(day.minusDays(1), zone),
                allDay = true,
                zone = zone,
            ),
        )
    }

    // ---- 新建日程默认起点 ----

    @Test
    fun `今天新建沿用下一个整点`() {
        val start = defaultEventStart(day, at(day, 14, 20), zone)
        assertEquals(at(day, 15), start)
    }

    @Test
    fun `非今天新建落在上午九点`() {
        assertEquals(at(day.plusDays(2), 9), defaultEventStart(day.plusDays(2), at(day, 23), zone))
        assertEquals(at(day.minusDays(2), 9), defaultEventStart(day.minusDays(2), at(day, 23), zone))
    }

    @Test
    fun `小时标题补零`() {
        assertEquals("06:00", hourLabel(6))
        assertEquals("23:00", hourLabel(23))
    }

    // ---- 日程转块 ----

    @Test
    fun `日程转块保留颜色与重复`() {
        val entry = ScheduleEntry(
            id = 3L,
            title = "晨会",
            startAt = at(day, 9),
            endAt = at(day, 10),
            colorArgb = 0xFF6FD3B4,
            repeat = Repeat.daily(),
            createdAt = at(day, 8),
        )
        val block = scheduleBlock(entry)
        assertEquals("event-3", block.key)
        assertFalse(block.isTask)
        assertEquals(0xFF6FD3B4, block.colorArgb)
        assertTrue(block.repeat.isRepeating)
    }
}