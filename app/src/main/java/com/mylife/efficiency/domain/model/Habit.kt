package com.mylife.efficiency.domain.model

import java.time.Instant
import java.time.LocalDate

/** 习惯的记录方式：完成型、计数型、时长型、数值型。 */
enum class HabitRecordType {
    /** 完成型：打卡即完成，目标值恒为 1 */
    CHECK,

    /** 计数型：如每天 8 杯水 */
    COUNT,

    /** 时长型：如每天阅读 30 分钟 */
    DURATION,

    /** 数值型：如体重、里程 */
    VALUE,
}

/**
 * 单日打卡状态。
 *
 * 注意"未记录"不是一种状态——它表现为当天没有 HabitRecord 行，
 * 这样"没打开过 App"和"明确标记为没做到"可以区分开。
 */
enum class HabitStatus {
    /** 达成目标 */
    DONE,

    /** 明确未达成 */
    MISSED,

    /** 主动跳过（不计入完成率分母） */
    SKIPPED,

    /** 非计划日（重复规则不覆盖这天） */
    OFF_PLAN,
}

/** 习惯定义。 */
data class Habit(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val recordType: HabitRecordType = HabitRecordType.CHECK,
    /** CHECK 型恒为 1；其余为达成所需的值。 */
    val targetValue: Double = 1.0,
    val unit: String = "",
    val categoryId: Long? = null,
    val iconKey: String = "",
    val colorArgb: Long = 0xFF6FD3B4,
    val repeat: Repeat = Repeat.daily(),
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    /**
     * 每天的提醒时刻（本地时间的「分钟数」，0..1439），null = 不提醒。
     *
     * 存时刻而不是绝对时间戳：习惯是每天重复的，提醒应该跟着"今天的几点"走，
     * 而不是固定在创建那天的某个瞬间。派生闹钟由 ReminderSync 按它算下一次触发点。
     */
    val reminderMinutesOfDay: Int? = null,
    val createdAt: Instant,
)

/**
 * 某一天的习惯记录。(habitId, date) 唯一，重复打卡走 upsert。
 *
 * date 是本地日期（epochDay 持久化），不是时刻，
 * 因此跨时区旅行或夏令时都不会把"10 月 29 日的打卡"挪到别的日子。
 */
data class HabitRecord(
    val id: Long = 0L,
    val habitId: Long,
    val date: LocalDate,
    val value: Double = 0.0,
    val status: HabitStatus = HabitStatus.DONE,
    val note: String = "",
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isDone: Boolean get() = status == HabitStatus.DONE
}
