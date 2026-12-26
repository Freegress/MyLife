package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface FocusRepository {
    fun observeRecent(limit: Int = 20): Flow<List<FocusSession>>

    /** 指定时间窗口内开始的会话（按开始时间升序），用于"今天的专注"列表。 */
    fun observeStartedBetween(from: Instant, to: Instant): Flow<List<FocusSession>>

    fun observeByTask(taskId: Long): Flow<List<FocusSession>>

    suspend fun get(id: Long): FocusSession?

    /** 当前进行中的会话（RUNNING 或 PAUSED），冷启动恢复计时用。 */
    suspend fun active(): FocusSession?

    suspend fun start(session: FocusSession): Long

    /** 修改本轮目标。null 表示切换为正计时。 */
    suspend fun updateTarget(id: Long, seconds: Int?): Boolean

    suspend fun updateProgress(
        id: Long,
        status: FocusStatus,
        elapsedSeconds: Long,
        segmentStartedAt: Instant?,
    )

    /** 结束会话，有效时长由调用方按时间戳算好传入。 */
    suspend fun finish(id: Long, status: FocusStatus, endedAt: Instant, elapsedSeconds: Long)

    suspend fun totalCompletedSeconds(from: Instant, to: Instant): Long

    /** 按分类聚合的已完成专注秒数，key = 分类 id（null 表示无分类/任务已删）。 */
    suspend fun completedSecondsByCategory(from: Instant, to: Instant): Map<Long?, Long>
}
