package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.IntervalReminder
import kotlinx.coroutines.flow.Flow

/**
 * 定时提醒仓库（用户数据，不是派生台账）。
 *
 * 写入后由 `IntervalSync` 观察变化并重新对齐系统闹钟，
 * 调用方不需要自己排闹钟。
 */
interface IntervalReminderRepository {
    fun observeAll(): Flow<List<IntervalReminder>>

    suspend fun all(): List<IntervalReminder>

    suspend fun findById(id: Long): IntervalReminder?

    /** 插入或更新，返回主键。 */
    suspend fun upsert(reminder: IntervalReminder): Long

    suspend fun delete(id: Long)
}