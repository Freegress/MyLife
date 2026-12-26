package com.mylife.efficiency.domain.reminder

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 定时提醒口径的单测。
 *
 * 这里守的是"闹钟相位"这一条最容易悄悄错的性质：下一次永远严格晚于 now，
 * 且永远落在 anchor + k×interval 上。相位错了不会崩，只会让用户觉得
 * "说好每小时，结果整点不响、半点响"。
 */
class IntervalRulesTest {

    private val anchor: Instant = Instant.parse("2026-10-30T08:00:00Z")

    @Test
    fun `coerce keeps value inside range`() {
        assertEquals(30, IntervalRules.coerceIntervalMinutes(30))
        assertEquals(IntervalRules.MIN_INTERVAL_MINUTES, IntervalRules.coerceIntervalMinutes(0))
        assertEquals(IntervalRules.MIN_INTERVAL_MINUTES, IntervalRules.coerceIntervalMinutes(-5))
        assertEquals(IntervalRules.MAX_INTERVAL_MINUTES, IntervalRules.coerceIntervalMinutes(10_000))
    }

    @Test
    fun `max interval is exactly one day`() {
        assertEquals(1440, IntervalRules.MAX_INTERVAL_MINUTES)
    }

    @Test
    fun `next trigger returns anchor when anchor is in the future`() {
        val now = anchor.minusSeconds(60)
        assertEquals(anchor, IntervalRules.nextTrigger(anchor, 30, now))
    }

    @Test
    fun `next trigger is strictly after now at exact multiple`() {
        // now 正好落在 anchor + 2×30min 上：那一次已经该响了，要取再下一次。
        val now = anchor.plusSeconds(2 * 30 * 60L)
        val next = IntervalRules.nextTrigger(anchor, 30, now)
        assertEquals(anchor.plusSeconds(3 * 30 * 60L), next)
        assertTrue(next.isAfter(now))
    }

    @Test
    fun `next trigger keeps phase between multiples`() {
        val now = anchor.plusSeconds(31 * 60L) // 第 1 次之后 1 分钟
        val next = IntervalRules.nextTrigger(anchor, 30, now)
        assertEquals(anchor.plusSeconds(60 * 60L), next)
    }

    @Test
    fun `next trigger works for one day interval`() {
        val now = anchor.plusSeconds(25 * 60 * 60L) // 1 天 1 小时之后
        val next = IntervalRules.nextTrigger(anchor, IntervalRules.MAX_INTERVAL_MINUTES, now)
        assertEquals(anchor.plusSeconds(48 * 60 * 60L), next)
    }

    @Test
    fun `next trigger falls back to one minute for illegal interval`() {
        val now = anchor.plusSeconds(10)
        val next = IntervalRules.nextTrigger(anchor, 0, now)
        assertTrue(next.isAfter(now))
        assertEquals(anchor.plusSeconds(60), next)
    }

    @Test
    fun `next trigger handles now before anchor`() {
        val next = IntervalRules.nextTrigger(anchor, 15, anchor.minusSeconds(3600))
        assertEquals(anchor, next)
    }

    @Test
    fun `is due is false for future anchor`() {
        assertFalse(IntervalRules.isDue(anchor, 30, anchor.minusSeconds(1)))
    }

    @Test
    fun `is due is true at and after anchor`() {
        assertTrue(IntervalRules.isDue(anchor, 30, anchor))
        assertTrue(IntervalRules.isDue(anchor, 30, anchor.plusSeconds(600)))
    }

    @Test
    fun `illegal interval is coerced instead of silently skipped`() {
        // 库里的间隔在写入时就被夹到 ≥1 分钟，所以"间隔 0"不是"永不到期"，
        // 而是"按 1 分钟算"——不能因为脏数据把提醒变成静默失效。
        assertTrue(IntervalRules.isDue(anchor, 0, anchor.plusSeconds(600)))
        assertTrue(IntervalRules.isDue(anchor, -3, anchor.plusSeconds(600)))
    }
}