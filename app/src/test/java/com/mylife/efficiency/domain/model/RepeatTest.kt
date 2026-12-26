package com.mylife.efficiency.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 重复规则的日期语义。
 * 位图约定：周一 = bit0 …… 周日 = bit6，改动这里等于改动所有日历展开结果。
 */
class RepeatTest {

    @Test
    fun `weekly builds the expected bit mask`() {
        // 2026-10-29 是周四
        val thursday = LocalDate.of(2026, 10, 29)
        assertEquals(DayOfWeek.THURSDAY, thursday.dayOfWeek)

        val mask = Repeat.weekly(DayOfWeek.MONDAY, DayOfWeek.THURSDAY).daysMask
        assertEquals(0b0001001, mask)
    }

    @Test
    fun `weekly only occurs on the selected weekdays`() {
        val repeat = Repeat.weekly(DayOfWeek.MONDAY)

        assertTrue(repeat.occursOn(LocalDate.of(2026, 10, 26))) // 周一
        assertFalse(repeat.occursOn(LocalDate.of(2026, 10, 27))) // 周二
        assertFalse(repeat.occursOn(LocalDate.of(2026, 11, 1))) // 周日
    }

    @Test
    fun `daily always occurs and none is not repeating`() {
        val daily = Repeat.daily()
        assertTrue(daily.occursOn(LocalDate.of(2026, 10, 29)))
        assertTrue(daily.occursOn(LocalDate.of(2027, 1, 1)))
        assertTrue(daily.isRepeating)

        assertFalse(Repeat.none.isRepeating)
    }

    @Test
    fun `empty weekly mask falls back to every day`() {
        // 脏数据（mask = 0）不应导致规则永不触发
        val broken = Repeat.weeklyMask(0)
        assertTrue(broken.occursOn(LocalDate.of(2026, 10, 29)))
        assertTrue(broken.occursOn(LocalDate.of(2026, 10, 30)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `weekly requires at least one day`() {
        Repeat.weekly()
    }
}
