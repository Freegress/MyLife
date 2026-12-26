package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.Reminder
import com.mylife.efficiency.domain.model.ReminderKind
import kotlinx.coroutines.flow.Flow

/**
 * 提醒台账仓库。
 *
 * 写入方只有 ReminderSync（派生同步），UI 不直接调用它——
 * 用户在编辑器里改的是任务/日程/习惯上的提醒字段。
 */
interface ReminderRepository {
    fun observeAll(): Flow<List<Reminder>>

    suspend fun all(): List<Reminder>

    /** 未来的、已启用的提醒（用于"接下来会提醒什么"的展示与重排）。 */
    suspend fun upcoming(now: java.time.Instant): List<Reminder>

    suspend fun upsert(reminder: Reminder): Long

    suspend fun deleteByTarget(kind: ReminderKind, targetId: Long)

    suspend fun delete(id: Long)

    suspend fun deleteAll()
}