package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.Habit
import kotlinx.coroutines.flow.Flow

interface HabitRepository {
    /** 未归档的习惯。 */
    fun observeActive(): Flow<List<Habit>>

    fun observeAll(): Flow<List<Habit>>

    suspend fun get(id: Long): Habit?

    suspend fun count(): Int

    suspend fun create(habit: Habit): Long

    suspend fun update(habit: Habit)

    /** 归档保留打卡历史，不删除数据。 */
    suspend fun setArchived(id: Long, archived: Boolean)

    suspend fun delete(id: Long)
}
