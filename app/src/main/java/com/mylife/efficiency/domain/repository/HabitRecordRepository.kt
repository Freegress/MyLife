package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.HabitRecord
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface HabitRecordRepository {
    fun observeByHabit(habitId: Long): Flow<List<HabitRecord>>

    /** 闭区间，按本地日期。 */
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<HabitRecord>>

    suspend fun get(habitId: Long, date: LocalDate): HabitRecord?

    suspend fun listForHabit(habitId: Long, from: LocalDate, to: LocalDate): List<HabitRecord>

    suspend fun countDone(habitId: Long, from: LocalDate, to: LocalDate): Int

    /**
     * 写入/覆盖某天记录。同一天重复打卡是覆盖而不是新增一行（唯一索引兜底）。
     * 返回该记录的 id。
     */
    suspend fun upsert(record: HabitRecord): Long

    suspend fun delete(habitId: Long, date: LocalDate)
}
