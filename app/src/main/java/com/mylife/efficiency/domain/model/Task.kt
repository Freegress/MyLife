package com.mylife.efficiency.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** 任务优先级。rank 用于排序与持久化（数值越大越靠前）。 */
enum class Priority(val rank: Int) {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    URGENT(4),
    ;

    companion object {
        fun fromRank(rank: Int): Priority = entries.firstOrNull { it.rank == rank } ?: MEDIUM
    }
}

/**
 * 任务状态。与日程状态刻意分开：日程的"已过期/进行中"由时间推导，不落库。
 */
enum class TaskStatus {
    /** 待办 */
    TODO,

    /** 进行中 */
    DOING,

    /** 已完成 */
    DONE,
}

/** 重复规则的种类。第一版只支持"无 / 每天 / 每周"。 */
enum class RepeatKind {
    NONE,
    DAILY,
    WEEKLY,
}

/**
 * 重复规则。
 *
 * [daysMask] 是周几位图，周一为 bit0、周日为 bit6，仅 WEEKLY 使用。
 * 空位图 0 按"每周的每一天"处理，避免脏数据导致规则永不触发。
 */
data class Repeat(
    val kind: RepeatKind = RepeatKind.NONE,
    val daysMask: Int = 0,
) {
    /** 该规则是否在某天产生一次实例。NONE 表示只发生一次，不参与日历展开。 */
    fun occursOn(date: LocalDate): Boolean = when (kind) {
        RepeatKind.NONE -> true
        RepeatKind.DAILY -> true
        RepeatKind.WEEKLY -> daysMask == 0 || (daysMask and (1 shl (date.dayOfWeek.value - 1))) != 0
    }

    val isRepeating: Boolean get() = kind != RepeatKind.NONE

    companion object {
        val none = Repeat()

        fun daily() = Repeat(RepeatKind.DAILY)

        fun weekly(vararg days: DayOfWeek): Repeat {
            require(days.isNotEmpty()) { "weekly 至少需要一天" }
            val mask = days.fold(0) { acc, day -> acc or (1 shl (day.value - 1)) }
            return Repeat(RepeatKind.WEEKLY, mask)
        }

        fun weeklyMask(mask: Int) = Repeat(RepeatKind.WEEKLY, mask)
    }
}

/**
 * 任务。时间戳统一用 Instant（UTC 时刻），"某一天"的语义才用 LocalDate。
 *
 * categoryId 为 null 表示"未分类"。分类被删除时数据库把该字段置空（ON DELETE SET NULL），
 * 任务本身不会被级联删除。
 */
data class Task(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val status: TaskStatus = TaskStatus.TODO,
    val priority: Priority = Priority.MEDIUM,
    val categoryId: Long? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val dueAt: Instant? = null,
    val plannedStartAt: Instant? = null,
    val plannedEndAt: Instant? = null,
    val estimatedMinutes: Int? = null,
    val actualSeconds: Long = 0L,
    val completedAt: Instant? = null,
    val repeat: Repeat = Repeat.none,
    val reminderAt: Instant? = null,
    // 留空时实时采用分类样式。单条任务的自选样式不会改写分类本身。
    val iconKey: String? = null,
    val colorArgb: Long? = null,
    val occurrences: Map<LocalDate, TaskOccurrence> = emptyMap(),
    val occurrenceDate: LocalDate? = null,
) {
    val isCompleted: Boolean get() = status == TaskStatus.DONE
}
