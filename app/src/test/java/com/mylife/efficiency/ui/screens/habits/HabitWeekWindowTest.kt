package com.mylife.efficiency.ui.screens.habits

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.model.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * 习惯列表横滑打卡格的单测。
 *
 * 只断言三件事：窗口的起止、今天唯一的标记、每一格的状态与可点性来自什么。
 * 状态本身的口径在 [HabitStatsTest] 里已经钉死，这里不重复验证，只验证映射关系。
 */
class HabitWeekWindowTest {

    private val today: LocalDate = LocalDate.of(2026, 10, 29) // 星期四

    private fun habit(repeat: Repeat = Repeat.daily()) = Habit(
        id = 1L,
        name = "习惯",
        repeat = repeat,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    private fun record(
        date: LocalDate,
        status: HabitStatus = HabitStatus.DONE,
    ) = HabitRecord(
        habitId = 1L,
        date = date,
        value = 1.0,
        status = status,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    // ---- 日期窗口 ----

    @Test
    fun habitStripDates_isThirtyDaysAscendingEndingToday() {
        val dates = habitStripDates(today)

        assertEquals(HABIT_STRIP_DAYS, dates.size)
        assertEquals(today.minusDays((HABIT_STRIP_DAYS - 1).toLong()), dates.first())
        assertEquals(today, dates.last())
        // 升序：每一列都比前一列晚一天。
        assertEquals(dates.sorted(), dates)
    }

    @Test
    fun habitStripDates_respectsCustomLength() {
        val dates = habitStripDates(today, days = 3)

        assertEquals(listOf(today.minusDays(2), today.minusDays(1), today), dates)
    }

    @Test
    fun habitStripDates_treatsNonPositiveLengthAsSingleDay() {
        assertEquals(listOf(today), habitStripDates(today, days = 0))
    }

    // ---- 每格状态 ----

    @Test
    fun stripCells_matchesDateColumns() {
        val cells = habit().stripCells(emptyMap(), today)

        assertEquals(habitStripDates(today), cells.map { it.date })
    }

    @Test
    fun stripCells_marksOnlyTodayAsToday() {
        val cells = habit().stripCells(emptyMap(), today)

        assertEquals(listOf(today), cells.filter { it.isToday }.map { it.date })
    }

    @Test
    fun stripCells_usesRecordStatusForEachDay() {
        val done = today.minusDays(2)
        val skipped = today.minusDays(4)
        val cells = habit().stripCells(
            records = mapOf(done to record(done), skipped to record(skipped, HabitStatus.SKIPPED)),
            today = today,
        )

        assertEquals(HabitDayState.ACHIEVED, cells.first { it.date == done }.state)
        assertEquals(HabitDayState.SKIPPED, cells.first { it.date == skipped }.state)
        assertEquals(HabitDayState.NOT_RECORDED, cells.first { it.date == today }.state)
    }

    @Test
    fun stripCells_pastUnrecordedPlanDayIsNotRecordedNotMissed() {
        val yesterday = today.minusDays(1)
        val cells = habit().stripCells(emptyMap(), today)

        // 没有记录 ≠ 没完成：格子上不画成失败。
        assertEquals(HabitDayState.NOT_RECORDED, cells.first { it.date == yesterday }.state)
    }

    // ---- 可点性 ----

    @Test
    fun stripCells_dailyHabitIsClickableOnEveryDay() {
        val cells = habit().stripCells(emptyMap(), today)

        assertTrue(cells.all { it.enabled })
    }

    @Test
    fun stripCells_offPlanDaysAreNotClickable() {
        // 只在周一重复；2026-10-26 是周一，today（2026-10-29）是周四。
        val mondayOnly = habit(Repeat.weeklyMask(0b0000001))
        val cells = mondayOnly.stripCells(emptyMap(), today)

        assertTrue(cells.first { it.date == LocalDate.of(2026, 10, 26) }.enabled)
        assertFalse(cells.first { it.date == today }.enabled)
        assertEquals(HabitDayState.OFF_PLAN, cells.first { it.date == today }.state)
    }

    // ---- 今天在哪一格 ----

    @Test
    fun todayIndex_pointsAtTodayCell() {
        val cells = habit().stripCells(emptyMap(), today)

        assertEquals(HABIT_STRIP_DAYS - 1, cells.todayIndex())
        assertTrue(cells[cells.todayIndex()].isToday)
    }

    @Test
    fun todayIndex_fallsBackToLastCellWhenWindowHasNoToday() {
        val cells = habit().stripCells(emptyMap(), today, days = 3)
            .map { it.copy(isToday = false) }

        assertEquals(cells.lastIndex, cells.todayIndex())
    }
}