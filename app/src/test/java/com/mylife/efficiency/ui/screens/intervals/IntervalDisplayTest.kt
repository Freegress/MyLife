package com.mylife.efficiency.ui.screens.intervals

import com.mylife.efficiency.domain.reminder.IntervalRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 间隔展示与输入换算的单测。
 *
 * 只钉三件事：整点小时说成小时、24 小时说成"每天"、
 * 输入解析与范围判定不静默吞掉非法值。
 * "下一次提醒怎么算"已经在 [com.mylife.efficiency.domain.reminder.IntervalRules]
 * 的实现里，由 Lead 的领域测试覆盖，这里不重复。
 */
class IntervalDisplayTest {

    @Test
    fun `minutes under an hour stay minutes`() {
        assertEquals(IntervalLabel.Minutes(45), IntervalDisplay.labelOf(45))
        assertEquals(IntervalLabel.Minutes(1), IntervalDisplay.labelOf(1))
        assertEquals(IntervalLabel.Minutes(59), IntervalDisplay.labelOf(59))
    }

    @Test
    fun `whole hours read as hours`() {
        assertEquals(IntervalLabel.Hours(2), IntervalDisplay.labelOf(120))
        assertEquals(IntervalLabel.Hours(8), IntervalDisplay.labelOf(480))
        assertEquals(IntervalLabel.Hours(12), IntervalDisplay.labelOf(720))
    }

    @Test
    fun `a full day reads as day`() {
        assertEquals(IntervalLabel.Day, IntervalDisplay.labelOf(IntervalRules.MAX_INTERVAL_MINUTES))
    }

    @Test
    fun `label is clamped into the legal range`() {
        // 越界数据（历史脏值/导入）不该让界面显示"每 0 分钟"或"每 5000 分钟"。
        assertEquals(IntervalLabel.Minutes(IntervalRules.MIN_INTERVAL_MINUTES), IntervalDisplay.labelOf(0))
        assertEquals(IntervalLabel.Day, IntervalDisplay.labelOf(5_000))
    }

    @Test
    fun `total minutes converts hours`() {
        assertEquals(45, IntervalDisplay.totalMinutes(45, inHours = false))
        assertEquals(120, IntervalDisplay.totalMinutes(2, inHours = true))
        assertEquals(1_440, IntervalDisplay.totalMinutes(24, inHours = true))
    }

    @Test
    fun `total minutes rejects zero and negatives`() {
        assertNull(IntervalDisplay.totalMinutes(0, inHours = false))
        assertNull(IntervalDisplay.totalMinutes(-5, inHours = false))
        assertNull(IntervalDisplay.totalMinutes(0, inHours = true))
    }

    @Test
    fun `total minutes rejects overflow`() {
        // 小时 × 60 溢出 Int 时返回 null，而不是回绕成一个很小的正数。
        assertNull(IntervalDisplay.totalMinutes(Int.MAX_VALUE, inHours = true))
    }

    @Test
    fun `parse amount accepts digits only`() {
        assertEquals(45, IntervalDisplay.parseAmount("45"))
        assertEquals(1440, IntervalDisplay.parseAmount(" 1440 "))
        assertNull(IntervalDisplay.parseAmount(""))
        assertNull(IntervalDisplay.parseAmount("1.5"))
        assertNull(IntervalDisplay.parseAmount("abc"))
        assertNull(IntervalDisplay.parseAmount("-3"))
        assertNull(IntervalDisplay.parseAmount("9 9"))
    }

    @Test
    fun `range check matches the product limits`() {
        assertTrue(IntervalDisplay.isWithinRange(IntervalRules.MIN_INTERVAL_MINUTES))
        assertTrue(IntervalDisplay.isWithinRange(IntervalRules.MAX_INTERVAL_MINUTES))
        assertFalse(IntervalDisplay.isWithinRange(0))
        assertFalse(IntervalDisplay.isWithinRange(IntervalRules.MAX_INTERVAL_MINUTES + 1))
    }

    @Test
    fun `convert amount keeps exact hours and drops the rest`() {
        assertEquals("2", IntervalDisplay.convertAmount("120", fromHours = false, toHours = true))
        assertEquals("", IntervalDisplay.convertAmount("45", fromHours = false, toHours = true))
        assertEquals("120", IntervalDisplay.convertAmount("2", fromHours = true, toHours = false))
        // 同一个单位不折腾用户的输入。
        assertEquals("3", IntervalDisplay.convertAmount("3", fromHours = true, toHours = true))
        assertEquals("", IntervalDisplay.convertAmount("abc", fromHours = false, toHours = true))
    }
}