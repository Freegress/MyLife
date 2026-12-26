package com.mylife.efficiency.ui.screens.goals

import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus
import com.mylife.efficiency.domain.repository.GoalRepository
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * 目标进度的口径全部在这里，页面只负责展示。
 *
 * 三条硬规则：
 * 1. 进度不落库，也不存百分比——每次都由"窗口 + 关联数据"算出来（ADR-029 的延伸）；
 * 2. 不同单位不相加：[GoalProgressSource] 决定分子是什么，[Goal] 的 unit 决定怎么念；
 * 3. 目标自己的开始/结束日期与周期窗口取交集，不能算到目标生效之前的数据。
 */

/** 目标当前周期的闭区间。 */
data class GoalWindow(val from: LocalDate, val to: LocalDate)

/**
 * 按周期取当前窗口：
 * - WEEK / MONTH：跟随设置里的起始星期取本周 / 本月；
 * - CUSTOM：按目标自己的起止日期（没有结束日期就算到今天）。
 * 最后再与目标自身的 [Goal.startDate] / [Goal.endDate] 取交集，保证窗口不越界。
 */
internal fun goalWindow(goal: Goal, today: LocalDate, startOfWeek: DayOfWeek): GoalWindow {
    val raw = when (goal.period) {
        GoalPeriod.WEEK -> {
            val from = today.with(TemporalAdjusters.previousOrSame(startOfWeek))
            GoalWindow(from = from, to = from.plusDays(6))
        }

        GoalPeriod.MONTH -> {
            val from = today.withDayOfMonth(1)
            GoalWindow(from = from, to = from.plusMonths(1).minusDays(1))
        }

        GoalPeriod.CUSTOM -> GoalWindow(from = goal.startDate, to = goal.endDate ?: today)
    }
    val from = maxOf(raw.from, goal.startDate)
    val to = goal.endDate?.let { minOf(raw.to, it) } ?: raw.to
    return if (to.isBefore(from)) GoalWindow(from = from, to = from) else GoalWindow(from, to)
}

/** 目标健康度，用于列表上的状态标记（不替代 status）。 */
enum class GoalHealth {
    /** 进行中，且没到期 */
    ON_TRACK,

    /** 进行中，但已经过了截止日期 */
    OVERDUE,

    /** 进行中，7 天内到期 */
    DUE_SOON,

    PAUSED,
    COMPLETED,
    ARCHIVED,
}

internal fun goalHealth(goal: Goal, today: LocalDate): GoalHealth = when (goal.status) {
    GoalStatus.PAUSED -> GoalHealth.PAUSED
    GoalStatus.COMPLETED -> GoalHealth.COMPLETED
    GoalStatus.ARCHIVED -> GoalHealth.ARCHIVED
    GoalStatus.ACTIVE -> {
        val end = goal.endDate
        when {
            end == null -> GoalHealth.ON_TRACK
            end.isBefore(today) -> GoalHealth.OVERDUE
            !end.isAfter(today.plusDays(7)) -> GoalHealth.DUE_SOON
            else -> GoalHealth.ON_TRACK
        }
    }
}

/** 进度值：分子用关联数据，分母是用户填的目标值。 */
data class GoalProgress(
    val achieved: Double,
    val target: Double,
    val hasData: Boolean,
) {
    /** 0..1；目标值非法时按 0 处理，不允许出现 Infinity/NaN 传到 UI。 */
    val ratio: Float
        get() = when {
            target <= 0.0 -> 0f
            achieved <= 0.0 -> 0f
            else -> (achieved / target).toFloat().coerceIn(0f, 1f)
        }

    val isReached: Boolean get() = target > 0.0 && achieved >= target
}

internal fun goalProgress(goal: Goal, achieved: Double, hasData: Boolean): GoalProgress =
    GoalProgress(achieved = achieved, target = goal.targetValue, hasData = hasData)

/** 数值展示：整数去掉小数尾巴，"2.5" 保留一位。 */
internal fun formatGoalValue(value: Double): String {
    val rounded = kotlin.math.round(value * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

/** 进度文案里的单位：用户没填单位时按口径给个默认说法。 */
internal fun goalUnitLabel(goal: Goal): String = when {
    goal.unit.isNotBlank() -> goal.unit
    goal.source == GoalProgressSource.TASK_COUNT -> "个任务"
    goal.source == GoalProgressSource.HABIT_COUNT -> "次打卡"
    else -> ""
}

/** 口径说明，直接显示给用户看，避免"这个 60% 是什么意思"。 */
internal fun goalSourceLabel(goal: Goal): String = when (goal.source) {
    GoalProgressSource.TASK_COUNT -> "按关联任务在周期内完成的条数计算"
    GoalProgressSource.HABIT_COUNT -> "按关联习惯在周期内达标的天数计算"
    GoalProgressSource.MANUAL_VALUE -> "按你手动填写的当前值计算"
}

internal fun goalPeriodLabel(goal: Goal): String = when (goal.period) {
    GoalPeriod.WEEK -> "每周"
    GoalPeriod.MONTH -> "每月"
    GoalPeriod.CUSTOM -> "自定义区间"
}
/** 窗口换算成 SQL 用的半开区间 [from 的 00:00, to 次日 00:00)。 */
internal fun GoalWindow.instants(zone: ZoneId): Pair<Instant, Instant> =
    from.atStartOfDay(zone).toInstant() to to.plusDays(1).atStartOfDay(zone).toInstant()

/**
 * 按口径取分子。TASK / HABIT 走仓库的聚合查询，MANUAL 直接用手填的当前值。
 * 分母永远是 [Goal.targetValue]，两者单位必须一致（不同单位不相加）。
 */
internal suspend fun goalAchievedValue(
    goal: Goal,
    window: GoalWindow,
    zone: ZoneId,
    repository: GoalRepository,
): Double {
    val (from, to) = window.instants(zone)
    return when (goal.source) {
        GoalProgressSource.TASK_COUNT -> repository.countCompletedTasks(goal.id, from, to).toDouble()
        GoalProgressSource.HABIT_COUNT -> repository.countDoneHabitRecords(goal.id, window.from, window.to).toDouble()
        GoalProgressSource.MANUAL_VALUE -> goal.manualValue
    }
}