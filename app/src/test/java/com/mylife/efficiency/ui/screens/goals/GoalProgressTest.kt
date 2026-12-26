package com.mylife.efficiency.ui.screens.goals

import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 目标进度的口径测试。
 *
 * 这些用例都是为了回答"这个数字是怎么算出来的"，所以每条都写死了输入与期望值，
 * 手工就能对上（阶段 6 验收要求：进度可解释、不靠猜）。
 */
class GoalProgressTest {

    private val today: LocalDate = LocalDate.of(2026, 10, 30) // 周五
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val createdAt: Instant = Instant.parse("2026-10-01T00:00:00Z")

    private fun goal(
        name: String = "读 4 本书",
        source: GoalProgressSource = GoalProgressSource.TASK_COUNT,
        targetValue: Double = 4.0,
        unit: String = "本",
        period: GoalPeriod = GoalPeriod.WEEK,
        startDate: LocalDate = LocalDate.of(2026, 10, 1),
        endDate: LocalDate? = null,
        status: GoalStatus = GoalStatus.ACTIVE,
        manualValue: Double = 0.0,
    ) = Goal(
        name = name,
        source = source,
        targetValue = targetValue,
        manualValue = manualValue,
        unit = unit,
        period = period,
        startDate = startDate,
        endDate = endDate,
        status = status,
        createdAt = createdAt,
    )

    @Test
    fun `每周窗口以设置的起始星期为准`() {
        val monday = goalWindow(goal(), today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 10, 26), monday.from)
        assertEquals(LocalDate.of(2026, 11, 1), monday.to)

        val sunday = goalWindow(goal(), today, DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 10, 25), sunday.from)
        assertEquals(LocalDate.of(2026, 10, 31), sunday.to)
    }

    @Test
    fun `每月窗口取自然月`() {
        val window = goalWindow(goal(period = GoalPeriod.MONTH), today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 10, 1), window.from)
        assertEquals(LocalDate.of(2026, 10, 31), window.to)
    }

    @Test
    fun `自定义窗口用目标自己的起止日期`() {
        val window = goalWindow(
            goal(
                period = GoalPeriod.CUSTOM,
                startDate = LocalDate.of(2026, 10, 10),
                endDate = LocalDate.of(2026, 10, 20),
            ),
            today,
            DayOfWeek.MONDAY,
        )
        assertEquals(LocalDate.of(2026, 10, 10), window.from)
        assertEquals(LocalDate.of(2026, 10, 20), window.to)
    }

    @Test
    fun `自定义窗口没有结束日期时算到今天`() {
        val window = goalWindow(
            goal(period = GoalPeriod.CUSTOM, startDate = LocalDate.of(2026, 10, 10)),
            today,
            DayOfWeek.MONDAY,
        )
        assertEquals(LocalDate.of(2026, 10, 10), window.from)
        assertEquals(today, window.to)
    }

    @Test
    fun `窗口不会早于目标开始日期`() {
        // 本周从 10-26 开始，但目标 10-29 才建立，窗口应该被裁剪。
        val window = goalWindow(goal(startDate = LocalDate.of(2026, 10, 29)), today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 10, 29), window.from)
        assertEquals(LocalDate.of(2026, 11, 1), window.to)
    }

    @Test
    fun `健康度按状态与截止日期判定`() {
        assertEquals(GoalHealth.ON_TRACK, goalHealth(goal(), today))
        assertEquals(GoalHealth.OVERDUE, goalHealth(goal(endDate = today.minusDays(1)), today))
        assertEquals(GoalHealth.DUE_SOON, goalHealth(goal(endDate = today.plusDays(3)), today))
        assertEquals(GoalHealth.PAUSED, goalHealth(goal(status = GoalStatus.PAUSED), today))
        assertEquals(GoalHealth.COMPLETED, goalHealth(goal(status = GoalStatus.COMPLETED), today))
        assertEquals(GoalHealth.ARCHIVED, goalHealth(goal(status = GoalStatus.ARCHIVED), today))
    }

    @Test
    fun `进度比例永远落在 0 到 1 之间`() {
        val half = goalProgress(goal(), achieved = 2.0, hasData = true)
        assertEquals(0.5f, half.ratio, 0.0001f)
        assertFalse(half.isReached)

        val over = goalProgress(goal(), achieved = 9.0, hasData = true)
        assertEquals(1f, over.ratio, 0.0001f)
        assertTrue(over.isReached)

        val empty = goalProgress(goal(), achieved = 0.0, hasData = false)
        assertEquals(0f, empty.ratio, 0.0001f)
        assertFalse(empty.isReached)
    }

    @Test
    fun `目标值非法时不产生无穷大比例`() {
        val broken = goalProgress(goal(targetValue = 0.0), achieved = 3.0, hasData = true)
        assertEquals(0f, broken.ratio, 0.0001f)
        assertFalse(broken.isReached)
    }

    @Test
    fun `数值展示整数去尾小数保留一位`() {
        assertEquals("3", formatGoalValue(3.0))
        assertEquals("2.5", formatGoalValue(2.46))
        assertEquals("0", formatGoalValue(0.0))
    }

    @Test
    fun `没填单位时按口径给默认说法`() {
        assertEquals("个任务", goalUnitLabel(goal(unit = "", source = GoalProgressSource.TASK_COUNT)))
        assertEquals("次打卡", goalUnitLabel(goal(unit = "", source = GoalProgressSource.HABIT_COUNT)))
        assertEquals("公斤", goalUnitLabel(goal(unit = "公斤", source = GoalProgressSource.MANUAL_VALUE)))
    }

    @Test
    fun `窗口换算成半开区间的瞬间`() {
        val window = GoalWindow(from = LocalDate.of(2026, 10, 26), to = LocalDate.of(2026, 10, 26))
        val (from, to) = window.instants(zone)
        assertEquals(LocalDate.of(2026, 10, 26).atStartOfDay(zone).toInstant(), from)
        assertEquals(LocalDate.of(2026, 10, 27).atStartOfDay(zone).toInstant(), to)
    }
}