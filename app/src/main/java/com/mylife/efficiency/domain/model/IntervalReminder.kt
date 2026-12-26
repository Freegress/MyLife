package com.mylife.efficiency.domain.model

import java.time.Instant

/**
 * 定时提醒：每隔一段时间提醒一次同一件事（喝水、远眺、站起来走动）。
 *
 * 与 [Task]/[Habit] 的"到点提醒"不同，它不是某个业务对象的附属属性，
 * 而是独立的一条用户数据，所以单独一张表、单独一条闹钟链。
 *
 * [anchorAt] 既是一次提醒的时刻，也是后续所有提醒的相位基准：
 * 第 n 次提醒 = anchorAt + n × [intervalMinutes]，这样即使 App 被杀了几天，
 * 重新对齐时也能算出"现在之后的下一次"，而不是从头再数一遍。
 */
data class IntervalReminder(
    val id: Long = 0L,
    val title: String,
    val note: String = "",
    /** 提醒间隔（分钟），范围见 [IntervalRules]。 */
    val intervalMinutes: Int,
    /** 第一次（也是相位基准）提醒时刻。 */
    val anchorAt: Instant,
    val enabled: Boolean = true,
    val createdAt: Instant = Instant.EPOCH,
)