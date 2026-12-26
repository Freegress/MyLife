package com.mylife.efficiency.ui.screens.habits

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.repository.HabitRecordRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 首页和习惯页写入同一套打卡记录。写入跟随页面的 ViewModel 生命周期。 */
internal class HabitRecorder(
    private val habitRecordRepository: HabitRecordRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    /**
     * 勾选/取消 [date] 那一天的记录。
     *
     * 日期不是"今天"是常态：横滑回看历史时补记或撤销都走这里，
     * 写入逻辑与今天完全一致（"完成一次"型才直接切，其余类型由界面先收数值）。
     */
    fun toggleCheck(habit: Habit, date: LocalDate) {
        if (!habit.isScheduledOn(date, clock.zone) || date > LocalDate.now(clock)) return
        scope.launch {
            val existing = habitRecordRepository.get(habit.id, date)
            if (existing != null && habit.isAchieved(existing)) {
                habitRecordRepository.delete(habit.id, date)
            } else {
                write(habit, date, value = habit.targetValue.coerceAtLeast(1.0), status = HabitStatus.DONE)
            }
        }
    }

    /** 数值型打卡：按实际值是否达到目标决定状态（历史日期同样适用）。 */
    fun recordValue(habit: Habit, date: LocalDate, value: Double) {
        if (!habit.isScheduledOn(date, clock.zone) || date > LocalDate.now(clock)) return
        if (value < 0.0) return
        scope.launch {
            val achieved = habit.targetValue > 0.0 && value >= habit.targetValue
            val status = if (achieved) HabitStatus.DONE else HabitStatus.MISSED
            write(habit, date, value = value, status = status)
        }
    }

    /** 跳过 [date]：不计入完成率分母，也不打断连续。 */
    fun skip(habit: Habit, date: LocalDate) {
        if (!habit.isScheduledOn(date, clock.zone) || date > LocalDate.now(clock)) return
        scope.launch {
            write(habit, date, value = 0.0, status = HabitStatus.SKIPPED)
        }
    }

    /** 清除 [date] 的记录，回到"未记录"。 */
    fun clear(habit: Habit, date: LocalDate) {
        scope.launch {
            habitRecordRepository.delete(habit.id, date)
        }
    }

    private suspend fun write(habit: Habit, date: LocalDate, value: Double, status: HabitStatus) {
        val now = clock.instant()
        habitRecordRepository.upsert(
            HabitRecord(
                id = 0L,
                habitId = habit.id,
                date = date,
                value = value,
                status = status,
                note = "",
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}
