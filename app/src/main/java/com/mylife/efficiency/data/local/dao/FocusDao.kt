package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mylife.efficiency.data.local.entity.FocusSessionEntity
import com.mylife.efficiency.domain.model.FocusStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY started_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE started_at >= :from AND started_at < :to ORDER BY started_at ASC")
    fun observeStartedBetween(from: Long, to: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE task_id = :taskId ORDER BY started_at DESC")
    fun observeByTask(taskId: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE id = :id")
    suspend fun findById(id: Long): FocusSessionEntity?

    /**
     * 当前进行中的会话（RUNNING 或 PAUSED）。
     *
     * 冷启动时用它恢复计时：有效时长由时间戳算，不依赖进程里活着的计时器。
     * 同一时刻只应该有一条，取最新的一条兜底。
     */
    @Query("SELECT * FROM focus_sessions WHERE status IN ('RUNNING', 'PAUSED') ORDER BY started_at DESC LIMIT 1")
    suspend fun findActive(): FocusSessionEntity?

    @Insert
    suspend fun insert(entity: FocusSessionEntity): Long

    @Update
    suspend fun update(entity: FocusSessionEntity)

    /** 仅改本轮目标，保持计时状态、已用时长和当前计时段起点不变。 */
    @Query(
        "UPDATE focus_sessions SET planned_seconds = :seconds " +
            "WHERE id = :id AND status IN ('RUNNING', 'PAUSED')",
    )
    suspend fun updateTarget(id: Long, seconds: Int?): Int

    /** 暂停 / 继续：把当前这一段结算进 elapsed_seconds，并改写段起点。 */
    @Query(
        "UPDATE focus_sessions SET status = :status, elapsed_seconds = :elapsedSeconds, " +
            "segment_started_at = :segmentStartedAt WHERE id = :id",
    )
    suspend fun updateProgress(
        id: Long,
        status: FocusStatus,
        elapsedSeconds: Long,
        segmentStartedAt: Long?,
    )

    /** 结束：写入结束时间与实际有效时长，段起点清空。 */
    @Query(
        "UPDATE focus_sessions SET status = :status, ended_at = :endedAt, " +
            "elapsed_seconds = :elapsedSeconds, segment_started_at = NULL WHERE id = :id",
    )
    suspend fun finish(id: Long, status: FocusStatus, endedAt: Long, elapsedSeconds: Long)

    /** 已完成专注的总秒数，用于统计页。口径 = 有效时长之和（不含暂停）。 */
    @Query(
        "SELECT COALESCE(SUM(elapsed_seconds), 0) FROM focus_sessions " +
            "WHERE status = 'COMPLETED' AND started_at >= :from AND started_at < :to",
    )
    suspend fun totalCompletedSeconds(from: Long, to: Long): Long

    /**
     * 按分类聚合已完成专注的秒数。
     *
     * 口径：只统计 COMPLETED 会话；按任务当前所属分类分组，
     * 任务被删（task_id 置空）或没挂分类的归到 category_id = NULL。
     */
    @Query(
        """
        SELECT t.category_id AS category_id,
               COALESCE(SUM(f.elapsed_seconds), 0) AS seconds
        FROM focus_sessions f
        LEFT JOIN tasks t ON t.id = f.task_id
        WHERE f.status = 'COMPLETED' AND f.started_at >= :from AND f.started_at < :to
        GROUP BY t.category_id
        """,
    )
    suspend fun completedSecondsByCategory(from: Long, to: Long): List<CategorySecondsRow>
}
