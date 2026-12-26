package com.mylife.efficiency.ui.screens.stats

import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.ui.screens.habits.HabitCompletion
import com.mylife.efficiency.ui.screens.habits.completionBetween
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * 统计口径的纯函数集合。
 *
 * 每个指标都必须能回答"分子是什么、分母是什么、区间怎么算"。
 * 区间边界只在这里算一次：页面、ViewModel、单测共用同一套，避免周起始日不一致。
 */

/** 统计区间类型。`key` 落偏好，改名不迁移。 */
enum class StatsRange(val key: String) {
    DAY("day"),
    WEEK("week"),
    MONTH("month"),
    CUSTOM("custom"),
    ;

    companion object {
        fun fromKey(key: String?): StatsRange = entries.firstOrNull { it.key == key } ?: WEEK
    }
}

/** 闭区间 [from, to]。 */
data class DateRange(val from: LocalDate, val to: LocalDate) {
    val dayCount: Int get() = (to.toEpochDay() - from.toEpochDay()).toInt() + 1

    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(from) && !date.isAfter(to)
}

/**
 * 取区间：
 * - DAY：锚点当天；
 * - WEEK：以设置里的起始星期为准的本周（不是 ISO 周一）；
 * - MONTH：锚点所在自然月；
 * - CUSTOM：默认近 30 天（包含今天），由调用方按自定义起止替换。
 */
internal fun statsRange(range: StatsRange, anchor: LocalDate, startOfWeek: DayOfWeek): DateRange =
    when (range) {
        StatsRange.DAY -> DateRange(anchor, anchor)
        StatsRange.WEEK -> {
            val from = anchor.with(TemporalAdjusters.previousOrSame(startOfWeek))
            DateRange(from, from.plusDays(6))
        }

        StatsRange.MONTH -> DateRange(anchor.withDayOfMonth(1), anchor.withDayOfMonth(1).plusMonths(1).minusDays(1))
        StatsRange.CUSTOM -> DateRange(anchor.minusDays(29), anchor)
    }

/** 半开区间 [startOfFirstDay, startOfDayAfterLast)，给 SQL 与 Instant 用。 */
internal fun DateRange.instants(zone: ZoneId): Pair<Instant, Instant> =
    from.atStartOfDay(zone).toInstant() to to.plusDays(1).atStartOfDay(zone).toInstant()

/** 分类维度的计划投入（分钟）。 */
data class CategoryShare(
    val categoryId: Long?,
    val minutes: Int,
)

/**
 * 按分类汇总计划投入分钟数。
 *
 * 口径：任务的 plannedStartAt 落在区间内，且填了预计时长才算；
 * 没有分类的归到 [categoryId] = null 一档，不丢弃也不硬塞进某个分类。
 */
internal fun plannedMinutesByCategory(
    tasks: List<Task>,
    range: DateRange,
    zone: ZoneId,
): List<CategoryShare> {
    val buckets = mutableMapOf<Long?, Int>()
    tasks.forEach { task ->
        val start = task.plannedStartAt ?: return@forEach
        val minutes = task.estimatedMinutes ?: return@forEach
        val day = start.atZone(zone).toLocalDate()
        if (day !in range) return@forEach
        buckets[task.categoryId] = (buckets[task.categoryId] ?: 0) + minutes
    }
    return buckets
        .map { (categoryId, minutes) -> CategoryShare(categoryId = categoryId, minutes = minutes) }
        .sortedByDescending { it.minutes }
}

/** 习惯在区间内的达标情况。 */
data class HabitRangeStats(
    val achieved: Int,
    val planned: Int,
    val habitCount: Int,
    val stableCount: Int,
) {
    val rate: Float get() = if (planned <= 0) 0f else achieved.toFloat() / planned
}

/** "稳定"的口径：区间内达标率 ≥ 80%，且至少有一次计划日。 */
internal const val STABLE_HABIT_RATE = 0.8f

internal fun habitRangeStats(
    habits: List<Habit>,
    recordsByHabit: Map<Long, Map<LocalDate, HabitRecord>>,
    range: DateRange,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): HabitRangeStats {
    var achieved = 0
    var planned = 0
    var stable = 0
    habits.forEach { habit ->
        val completion: HabitCompletion =
            habit.completionBetween(recordsByHabit[habit.id].orEmpty(), range.from, range.to, today, zone)
        achieved += completion.achieved
        planned += completion.planned
        if (completion.planned > 0 && completion.rate >= STABLE_HABIT_RATE) stable++
    }
    return HabitRangeStats(
        achieved = achieved,
        planned = planned,
        habitCount = habits.size,
        stableCount = stable,
    )
}

/** 分钟 -> "1 小时 20 分" / "40 分钟"；0 返回 null，让调用方决定显示空状态。 */
internal fun formatMinutes(minutes: Int): String? {
    if (minutes <= 0) return null
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$rest 分钟"
        rest == 0 -> "$hours 小时"
        else -> "$hours 小时 $rest 分钟"
    }
}

/** 秒 -> 与 [formatMinutes] 同样的口吻，用于专注时长。 */
internal fun formatSeconds(seconds: Long): String? {
    if (seconds <= 0) return null
    return formatMinutes((seconds / 60).toInt().coerceAtLeast(1))
}

/** 分类名兜底：分类被删或没挂分类时显示"未分类"。 */
internal fun categoryLabel(categories: List<Category>, categoryId: Long?): String =
    categories.firstOrNull { it.id == categoryId }?.name ?: "未分类"

/** 完成率按整数百分比显示，分母为 0 时返回 null（不显示虚构的 0%）。 */
internal fun percentLabel(achieved: Int, planned: Int): String? {
    if (planned <= 0) return null
    return "${Math.round(achieved.toFloat() / planned * 100)}%"
}

internal fun percentLabel(rate: Float, hasData: Boolean): String? {
    if (!hasData) return null
    return "${Math.round(rate * 100)}%"
}
