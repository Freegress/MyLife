package com.mylife.efficiency.ui.screens.stats

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 统计口径测试：区间怎么取、计划投入怎么归堆、习惯达标率的分母是谁。
 * 每条用例都能对着原始数据手算出来（阶段 6 验收要求：数字能和原始记录对上）。
 */
class StatsModelsTest {

    private val today: LocalDate = LocalDate.of(2026, 10, 30) // 周五
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val now: Instant = Instant.parse("2026-10-01T00:00:00Z")

    private fun at(day: LocalDate, hour: Int = 9): Instant =
        day.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun `区间按日周月取`() {
        assertEquals(DateRange(today, today), statsRange(StatsRange.DAY, today, DayOfWeek.MONDAY))

        val week = statsRange(StatsRange.WEEK, today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 10, 26), week.from)
        assertEquals(LocalDate.of(2026, 11, 1), week.to)

        val month = statsRange(StatsRange.MONTH, today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 10, 1), month.from)
        assertEquals(LocalDate.of(2026, 10, 31), month.to)

        val custom = statsRange(StatsRange.CUSTOM, today, DayOfWeek.MONDAY)
        assertEquals(today, custom.to)
        assertEquals(today.minusDays(29), custom.from)
    }

    @Test
    fun `区间天数与包含判断`() {
        val week = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1))
        assertEquals(7, week.dayCount)
        assertTrue(week.contains(LocalDate.of(2026, 10, 30)))
        assertFalse(week.contains(LocalDate.of(2026, 11, 2)))
    }

    @Test
    fun `区间换算成半开区间`() {
        val range = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 10, 27))
        val (from, to) = range.instants(zone)
        assertEquals(LocalDate.of(2026, 10, 26).atStartOfDay(zone).toInstant(), from)
        assertEquals(LocalDate.of(2026, 10, 28).atStartOfDay(zone).toInstant(), to)
    }

    @Test
    fun `计划投入按分类汇总并排除了区间外的任务`() {
        val range = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1))
        val tasks = listOf(
            task(id = 1, categoryId = 1, plannedAt = at(LocalDate.of(2026, 10, 26)), minutes = 60),
            task(id = 2, categoryId = 1, plannedAt = at(LocalDate.of(2026, 10, 27)), minutes = 30),
            task(id = 3, categoryId = null, plannedAt = at(LocalDate.of(2026, 10, 28)), minutes = 45),
            // 区间外：不该出现
            task(id = 4, categoryId = 1, plannedAt = at(LocalDate.of(2026, 11, 5)), minutes = 120),
            // 没填预计时长：也不算投入
            task(id = 5, categoryId = 2, plannedAt = at(LocalDate.of(2026, 10, 29)), minutes = null),
            // 没有排期：不算
            task(id = 6, categoryId = 2, plannedAt = null, minutes = 30),
        )

        val shares = plannedMinutesByCategory(tasks, range, zone)

        assertEquals(2, shares.size)
        assertEquals(CategoryShare(categoryId = 1, minutes = 90), shares[0])
        assertEquals(CategoryShare(categoryId = null, minutes = 45), shares[1])
        // 全部为空时列表就是空，界面自己显示空状态
        assertTrue(plannedMinutesByCategory(emptyList(), range, zone).isEmpty())
    }

    @Test
    fun `习惯达标率的分母只算计划日且不含未来`() {
        val habit = habit(id = 1)
        val range = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1))
        val records = mapOf(
            1L to mapOf(
                LocalDate.of(2026, 10, 26) to record(habitId = 1, date = LocalDate.of(2026, 10, 26)),
                LocalDate.of(2026, 10, 27) to record(habitId = 1, date = LocalDate.of(2026, 10, 27)),
            ),
        )

        val stats = habitRangeStats(listOf(habit), records, range, today)

        // 10-26 到 10-30 共 5 个计划日（11-01 还没到，不进制分母）
        assertEquals(5, stats.planned)
        assertEquals(2, stats.achieved)
        assertEquals(1, stats.habitCount)
        assertEquals(0, stats.stableCount)
        assertEquals(0.4f, stats.rate, 0.0001f)
    }

    @Test
    fun `计数型习惯未达目标不算达标但仍在分母里`() {
        val habit = habit(id = 2, type = HabitRecordType.COUNT, target = 3.0)
        val range = DateRange(LocalDate.of(2026, 10, 30), LocalDate.of(2026, 10, 30))
        val records = mapOf(
            2L to mapOf(
                LocalDate.of(2026, 10, 30) to record(
                    habitId = 2,
                    date = LocalDate.of(2026, 10, 30),
                    value = 1.0,
                    status = HabitStatus.MISSED,
                ),
            ),
        )

        val stats = habitRangeStats(listOf(habit), records, range, today)

        assertEquals(1, stats.planned)
        assertEquals(0, stats.achieved)
        assertEquals(0.0f, stats.rate, 0.0001f)
    }

    @Test
    fun `跳过与非计划日不进分母`() {
        // 只每周一执行的习惯，在 10-26 ~ 11-01 这一周里只有一个计划日。
        val habit = habit(id = 3, repeat = com.mylife.efficiency.domain.model.Repeat.weekly(DayOfWeek.MONDAY))
        val range = DateRange(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1))
        val records = mapOf(
            3L to mapOf(
                LocalDate.of(2026, 10, 26) to record(
                    habitId = 3,
                    date = LocalDate.of(2026, 10, 26),
                    status = HabitStatus.SKIPPED,
                ),
            ),
        )

        val stats = habitRangeStats(listOf(habit), records, range, today)

        assertEquals(0, stats.planned)
        assertEquals(0, stats.achieved)
        assertNull(percentLabel(stats.achieved, stats.planned))
    }

    @Test
    fun `时长的展示口径`() {
        assertEquals("1 小时 20 分钟", formatMinutes(80))
        assertEquals("2 小时", formatMinutes(120))
        assertEquals("45 分钟", formatMinutes(45))
        assertNull(formatMinutes(0))
        assertNull(formatMinutes(-5))

        assertEquals("1 小时 30 分钟", formatSeconds(5_400))
        assertNull(formatSeconds(0))
    }

    @Test
    fun `百分比在分母为零时不返回数字`() {
        assertNull(percentLabel(0, 0))
        assertNull(percentLabel(0.0f, hasData = false))
        assertEquals("25%", percentLabel(1, 4))
        assertEquals("50%", percentLabel(0.5f, hasData = true))
    }

    private fun task(
        id: Long,
        categoryId: Long?,
        plannedAt: Instant?,
        minutes: Int?,
    ) = Task(
        id = id,
        title = "任务 $id",
        categoryId = categoryId,
        createdAt = now,
        updatedAt = now,
        plannedStartAt = plannedAt,
        estimatedMinutes = minutes,
    )

    private fun habit(
        id: Long,
        type: HabitRecordType = HabitRecordType.CHECK,
        target: Double = 1.0,
        repeat: com.mylife.efficiency.domain.model.Repeat =
            com.mylife.efficiency.domain.model.Repeat.daily(),
    ) = Habit(
        id = id,
        name = "习惯 $id",
        recordType = type,
        targetValue = target,
        repeat = repeat,
        createdAt = now,
    )

    private fun record(
        habitId: Long,
        date: LocalDate,
        value: Double = 1.0,
        status: HabitStatus = HabitStatus.DONE,
    ) = HabitRecord(
        habitId = habitId,
        date = date,
        value = value,
        status = status,
        createdAt = now,
        updatedAt = now,
    )
}