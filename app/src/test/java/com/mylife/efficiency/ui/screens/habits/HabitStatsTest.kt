package com.mylife.efficiency.ui.screens.habits

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.model.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * 习惯统计口径的单测。
 *
 * 这些断言直接对应阶段 4 提示词里写死的统计规则：
 * 连续只按计划日算、跳过与非计划日不计失败也不进分母、未记录不等于未完成、
 * 数值型按"实际值 ≥ 目标"算达标。口径一改，这里先红。
 */
class HabitStatsTest {

    private val today: LocalDate = LocalDate.of(2026, 10, 29) // 星期四

    private fun habit(
        id: Long = 1L,
        type: HabitRecordType = HabitRecordType.CHECK,
        target: Double = 1.0,
        repeat: Repeat = Repeat.daily(),
    ) = Habit(
        id = id,
        name = "习惯$id",
        recordType = type,
        targetValue = target,
        repeat = repeat,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    @Test
    fun creationDayIsFirstEligibleLocalDateEvenWithEarlierRecords() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        val newHabit = habit().copy(createdAt = today.atTime(0, 3).atZone(zone).toInstant())
        val yesterday = today.minusDays(1)
        val records = mapOf(yesterday to record(yesterday), today to record(today))
        assertEquals(HabitDayState.OFF_PLAN, newHabit.dayStateOf(yesterday, records[yesterday], today, zone))
        assertEquals(HabitCompletion(1, 1), newHabit.completionBetween(records, today.minusWeeks(3), today, today, zone))
    }

    private fun record(
        date: LocalDate,
        habitId: Long = 1L,
        value: Double = 1.0,
        status: HabitStatus = HabitStatus.DONE,
    ) = HabitRecord(
        habitId = habitId,
        date = date,
        value = value,
        status = status,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    // ---- 达标判定 ----

    @Test
    fun checkType_isAchievedOnlyWhenStatusDone() {
        val check = habit()
        assertTrue(check.isAchieved(record(today)))
        assertFalse(check.isAchieved(record(today, status = HabitStatus.MISSED)))
        assertFalse(check.isAchieved(record(today, status = HabitStatus.SKIPPED)))
        assertFalse(check.isAchieved(null))
    }

    @Test
    fun countType_isAchievedWhenValueReachesTarget() {
        val count = habit(type = HabitRecordType.COUNT, target = 3.0)
        assertFalse(count.isAchieved(record(today, value = 2.0)))
        assertTrue(count.isAchieved(record(today, value = 3.0)))
        assertTrue(count.isAchieved(record(today, value = 5.0)))
    }

    @Test
    fun targetLabel_isNullForCheckType() {
        assertEquals(null, habit().targetLabel())
        assertEquals("3 次", habit(type = HabitRecordType.COUNT, target = 3.0).copy(unit = "次").targetLabel())
    }

    // ---- 单日状态 ----

    @Test
    fun dayState_futureDateIsFuture() {
        assertEquals(
            HabitDayState.FUTURE,
            habit().dayStateOf(today.plusDays(1), null, today),
        )
    }

    @Test
    fun dayState_offPlanBeatsMissingRecord() {
        val weekly = habit(repeat = Repeat.weekly(DayOfWeek.MONDAY))
        // 2026-10-29 是星期四，不在「每周一」的计划内。
        assertEquals(HabitDayState.OFF_PLAN, weekly.dayStateOf(today, null, today))
    }

    @Test
    fun dayState_missingRecordIsNotRecordedNotMissed() {
        assertEquals(HabitDayState.NOT_RECORDED, habit().dayStateOf(today, null, today))
    }

    @Test
    fun dayState_distinguishesPartialFromMissed() {
        val count = habit(type = HabitRecordType.COUNT, target = 3.0)
        assertEquals(
            HabitDayState.PARTIAL,
            count.dayStateOf(today, record(today, value = 1.0, status = HabitStatus.MISSED), today),
        )
        assertEquals(
            HabitDayState.MISSED,
            count.dayStateOf(today, record(today, value = 0.0, status = HabitStatus.MISSED), today),
        )
        assertEquals(
            HabitDayState.SKIPPED,
            count.dayStateOf(today, record(today, value = 0.0, status = HabitStatus.SKIPPED), today),
        )
    }

    // ---- 连续天数 ----

    @Test
    fun currentStreak_countsOnlyPlannedDays() {
        val weekly = habit(repeat = Repeat.weekly(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        val records = mapOf(
            today to record(today), // 周四
            today.minusDays(3) to record(today.minusDays(3)), // 周一
            today.minusDays(7) to record(today.minusDays(7)), // 上周一
            today.minusDays(4) to record(today.minusDays(4)), // 周日：非计划日，不该被数
        )
        assertEquals(3, weekly.currentStreak(records, today))
    }

    @Test
    fun currentStreak_todayMissingDoesNotBreakChain() {
        val records = mapOf(
            today.minusDays(1) to record(today.minusDays(1)),
            today.minusDays(2) to record(today.minusDays(2)),
        )
        // 今天还没打卡：不能算断，否则每天早上一睁眼连续就归零。
        assertEquals(2, habit().currentStreak(records, today))
    }

    @Test
    fun currentStreak_brokenByMissedHistoryDay() {
        val records = mapOf(
            today to record(today),
            today.minusDays(1) to record(today.minusDays(1), status = HabitStatus.MISSED),
            today.minusDays(2) to record(today.minusDays(2)),
        )
        assertEquals(1, habit().currentStreak(records, today))
    }

    @Test
    fun currentStreak_skippedAndOffPlanAreNeutral() {
        val records = mapOf(
            today to record(today),
            today.minusDays(1) to record(today.minusDays(1), status = HabitStatus.SKIPPED),
            today.minusDays(2) to record(today.minusDays(2)),
        )
        assertEquals(2, habit().currentStreak(records, today))
    }

    @Test
    fun bestStreak_keepsHistoricalPeak() {
        val records = (0..2).associate { offset ->
            today.minusDays(offset.toLong()) to record(today.minusDays(offset.toLong()))
        } + (10..12).associate { offset ->
            today.minusDays(offset.toLong()) to record(today.minusDays(offset.toLong()))
        }
        assertEquals(3, habit().bestStreak(records, today))
    }

    // ---- 完成率 ----

    @Test
    fun completionBetween_skippedAndOffPlanNotInDenominator() {
        val count = habit(type = HabitRecordType.COUNT, target = 2.0)
        val from = today.minusDays(2)
        val records = mapOf(
            today to record(today, value = 2.0),
            today.minusDays(1) to record(today.minusDays(1), status = HabitStatus.SKIPPED),
            from to record(from, value = 1.0, status = HabitStatus.MISSED),
        )
        val completion = count.completionBetween(records, from, today, today)
        assertEquals(2, completion.planned)
        assertEquals(1, completion.achieved)
        assertEquals(0.5f, completion.rate, 0.001f)
    }

    @Test
    fun completionBetween_zeroPlannedDoesNotDivideByZero() {
        val weekly = habit(repeat = Repeat.weekly(DayOfWeek.MONDAY))
        val from = today
        val completion = weekly.completionBetween(emptyMap(), from, today, today)
        assertEquals(0, completion.planned)
        assertEquals(0f, completion.rate, 0.001f)
    }

    // ---- 展示 ----

    @Test
    fun formatHabitValue_dropsTrailingZeroIfWhole() {
        assertEquals("3", formatHabitValue(3.0))
        assertEquals("2.5", formatHabitValue(2.5))
        assertEquals("0", formatHabitValue(0.0))
    }
}
