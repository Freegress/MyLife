package com.mylife.efficiency.ui.screens.habits

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.HabitStatus
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * 某一天的打卡状态。列表、日历热力图、统计三处共用同一套判定，
 * 避免"列表说完成、统计说没完成"这种经典分裂。
 */
enum class HabitDayState {
    /** 今天之后，还没到。 */
    FUTURE,

    /** 重复规则不包含这一天：不要求打卡，也不计入完成率分母。 */
    OFF_PLAN,

    /** 计划日，但没有记录。和"未完成"是两件事。 */
    NOT_RECORDED,

    /** 已达标。 */
    ACHIEVED,

    /** 有记录但未达标（例如目标 8 杯只喝了 3 杯）。 */
    PARTIAL,

    /** 明确记为未完成。 */
    MISSED,

    /** 主动跳过。不计入完成率分母，也不打断连续。 */
    SKIPPED,
}

/** 计划日：只有计划日才要求打卡。 */
internal fun Habit.isScheduledOn(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    date >= createdAt.atZone(zone).toLocalDate() && repeat.occursOn(date)

/**
 * 达标定义，四种类型统一入口：
 * - CHECK：勾上就是达标；
 * - COUNT / DURATION / VALUE：实际值 ≥ 目标值才算达标（不看 status，避免手工改状态绕过口径）。
 */
internal fun Habit.isAchieved(record: HabitRecord?): Boolean {
    if (record == null) return false
    if (record.status == HabitStatus.SKIPPED || record.status == HabitStatus.OFF_PLAN) return false
    return when (recordType) {
        HabitRecordType.CHECK -> record.status == HabitStatus.DONE
        else -> targetValue > 0.0 && record.value >= targetValue
    }
}

/** 把"习惯 + 当天记录"折算成一个状态。 */
internal fun Habit.dayStateOf(date: LocalDate, record: HabitRecord?, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): HabitDayState {
    if (date.isAfter(today)) return HabitDayState.FUTURE
    if (!isScheduledOn(date, zone)) return HabitDayState.OFF_PLAN
    if (record == null) return HabitDayState.NOT_RECORDED
    return when {
        record.status == HabitStatus.SKIPPED -> HabitDayState.SKIPPED
        record.status == HabitStatus.OFF_PLAN -> HabitDayState.OFF_PLAN
        isAchieved(record) -> HabitDayState.ACHIEVED
        record.value > 0.0 -> HabitDayState.PARTIAL
        else -> HabitDayState.MISSED
    }
}

/**
 * 当前连续天数。
 *
 * 口径：
 * - 只数计划日，非计划日直接跨过去；
 * - 跳过日（SKIPPED）算中性，不打断也不加数；
 * - 今天还没记录不算断（今天还没过完），但历史计划日没记录就算断——"未记录"不等于"完成"。
 */
internal fun Habit.currentStreak(
    records: Map<LocalDate, HabitRecord>,
    today: LocalDate,
    lookBackDays: Int = HABIT_STREAK_LOOKBACK_DAYS,
    zone: ZoneId = ZoneId.systemDefault(),
): Int {
    var streak = 0
    var date = today
    var steps = 0
    val creation = createdAt.atZone(zone).toLocalDate()
    while (steps < lookBackDays && date >= creation) {
        if (isScheduledOn(date, zone)) {
            when (dayStateOf(date, records[date], today, zone)) {
                HabitDayState.ACHIEVED -> streak++
                HabitDayState.NOT_RECORDED -> if (date != today) return streak
                HabitDayState.PARTIAL, HabitDayState.MISSED -> return streak
                HabitDayState.SKIPPED, HabitDayState.OFF_PLAN, HabitDayState.FUTURE -> Unit
            }
        }
        date = date.minusDays(1)
        steps++
    }
    return streak
}

/** 历史最长连续：从最早一条记录那天开始扫到今天。 */
internal fun Habit.bestStreak(
    records: Map<LocalDate, HabitRecord>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): Int {
    val earliest = records.keys.minOrNull() ?: return 0
    if (earliest.isAfter(today)) return 0
    var best = 0
    var run = 0
    var date = maxOf(earliest, createdAt.atZone(zone).toLocalDate())
    while (!date.isAfter(today)) {
        if (isScheduledOn(date, zone)) {
            when (dayStateOf(date, records[date], today, zone)) {
                HabitDayState.ACHIEVED -> {
                    run++
                    if (run > best) best = run
                }
                // 跳过和非计划日都是中性：既不加数也不清零。
                HabitDayState.SKIPPED, HabitDayState.OFF_PLAN -> Unit
                else -> run = 0
            }
        }
        date = date.plusDays(1)
    }
    return best
}

/** 完成率 = 达标天数 / 应打卡天数。跳过与非计划日不进分母。 */
internal data class HabitCompletion(val achieved: Int, val planned: Int) {
    val rate: Float get() = if (planned <= 0) 0f else achieved.toFloat() / planned
}

internal fun Habit.completionBetween(
    records: Map<LocalDate, HabitRecord>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): HabitCompletion {
    var achieved = 0
    var planned = 0
    var date = maxOf(from, createdAt.atZone(zone).toLocalDate())
    while (!date.isAfter(to)) {
        if (!date.isAfter(today) && isScheduledOn(date, zone)) {
            when (dayStateOf(date, records[date], today, zone)) {
                HabitDayState.ACHIEVED -> {
                    achieved++
                    planned++
                }
                HabitDayState.SKIPPED, HabitDayState.OFF_PLAN -> Unit
                else -> planned++
            }
        }
        date = date.plusDays(1)
    }
    return HabitCompletion(achieved = achieved, planned = planned)
}

/** 数值展示：整数不带小数点，"8" 而不是 "8.0"。 */
internal fun formatHabitValue(value: Double): String =
    if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.ROOT, "%.1f", value)
    }

/** 时长可以用小时等自定义单位。回填 0.25 小时时不能四舍五入成 0.3。 */
internal fun Habit.editableAmount(value: Double): String =
    if (recordType == HabitRecordType.DURATION && value.isFinite()) {
        java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    } else {
        formatHabitValue(value)
    }

/** 目标描述，例如 "8 杯" / "30 分钟" / "1 次"。CHECK 型返回 null，由界面换成"完成一次"。 */
internal fun Habit.targetLabel(): String? {
    if (recordType == HabitRecordType.CHECK) return null
    val amount = editableAmount(targetValue)
    return if (unit.isBlank()) amount else "$amount $unit"
}

/** 列表与统计只看最近这么多天，避免一次把几年记录读进内存。 */
internal const val HABIT_STREAK_LOOKBACK_DAYS = 400

/** 首页与列表读取的记录窗口。 */
internal const val HABIT_STATS_WINDOW_DAYS = 180L
