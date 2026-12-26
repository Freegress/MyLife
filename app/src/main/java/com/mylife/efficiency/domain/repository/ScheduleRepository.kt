package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.ScheduleEntry
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface ScheduleRepository {
    /** 与 [from, to) 有重叠的日程（跨天日程会在两天都出现）。 */
    fun observeOverlapping(from: Instant, to: Instant): Flow<List<ScheduleEntry>>

    /** 全量日程，供日历按视图范围在内存里展开重复规则。 */
    fun observeAll(): Flow<List<ScheduleEntry>>

    fun observeByTask(taskId: Long): Flow<List<ScheduleEntry>>

    suspend fun get(id: Long): ScheduleEntry?

    suspend fun create(entry: ScheduleEntry): Long

    suspend fun update(entry: ScheduleEntry)

    suspend fun delete(id: Long)
}
