package com.mylife.efficiency.domain.model

import java.time.Instant
import java.time.LocalDate

/** 目标进度从哪来。进度一律由规则计算，不直接存百分比。 */
enum class GoalProgressSource {
    /** 关联任务的完成数 */
    TASK_COUNT,

    /** 关联习惯的打卡次数 */
    HABIT_COUNT,

    /** 用户手动录入的数值（如体重达标） */
    MANUAL_VALUE,
}

/** 目标的统计周期。 */
enum class GoalPeriod {
    WEEK,
    MONTH,
    CUSTOM,
}

enum class GoalStatus {
    ACTIVE,
    PAUSED,
    COMPLETED,
    ARCHIVED,
}

/** 目标。进度不落库，由关联项实时计算（阶段 6 实现计算规则）。 */
data class Goal(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val source: GoalProgressSource = GoalProgressSource.TASK_COUNT,
    val targetValue: Double = 1.0,

    /** MANUAL_VALUE 口径下的当前值，由用户手动维护 */
    val manualValue: Double = 0.0,
    val unit: String = "",
    val period: GoalPeriod = GoalPeriod.WEEK,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val categoryId: Long? = null,
    val createdAt: Instant,
)

/** 目标与任务的关联。 */
data class GoalTaskLink(val goalId: Long, val taskId: Long)

/** 目标与习惯的关联。 */
data class GoalHabitLink(val goalId: Long, val habitId: Long)
