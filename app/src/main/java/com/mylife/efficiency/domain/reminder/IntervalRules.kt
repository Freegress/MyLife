package com.mylife.efficiency.domain.reminder

import java.time.Duration
import java.time.Instant

/**
 * 定时提醒的口径（纯函数，便于单测）。
 *
 * 产品约束（用户要求）：间隔最长 1 天；最短 1 分钟，避免排出一串立即触发的闹钟。
 */
object IntervalRules {
    const val MIN_INTERVAL_MINUTES = 1

    /** 1440 分钟 = 1 天，用户明确要求"提醒间隔最长 1 天"。 */
    const val MAX_INTERVAL_MINUTES = 24 * 60

    /** 输入校验：越界就夹到合法区间，不让界面把非法值写进库。 */
    fun coerceIntervalMinutes(raw: Int): Int =
        raw.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)

    /**
     * 现在之后的下一次提醒。
     *
     * 严格晚于 [now]（等于 now 的那次已经该响了，再排一次只会立刻弹重复通知），
     * 且永远与 [anchor] 同相位：anchor + k × interval。
     * [intervalMinutes] 非法（≤0）时退回 anchor 之后 1 分钟，避免除零与死循环。
     */
    fun nextTrigger(anchor: Instant, intervalMinutes: Int, now: Instant): Instant {
        if (anchor.isAfter(now)) return anchor
        val step = coerceIntervalMinutes(intervalMinutes)
        val stepMillis = Duration.ofMinutes(step.toLong()).toMillis()
        val elapsed = Duration.between(anchor, now).toMillis()
        // 向上取整到下一个整倍数，保证结果严格大于 now。
        val steps = elapsed / stepMillis + 1
        return anchor.plusMillis(steps * stepMillis)
    }

    /** 这条提醒当前是否已经"过期不候"（anchor 在未来则永远有效）。 */
    fun isDue(anchor: Instant, intervalMinutes: Int, now: Instant): Boolean =
        !anchor.isAfter(now) && coerceIntervalMinutes(intervalMinutes) > 0
}