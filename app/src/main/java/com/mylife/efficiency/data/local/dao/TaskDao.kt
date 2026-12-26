package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import androidx.room.OnConflictStrategy
import com.mylife.efficiency.data.local.entity.TaskOccurrenceEntity
import com.mylife.efficiency.domain.model.Priority
import java.time.Instant
import java.time.LocalDate
import com.mylife.efficiency.data.local.entity.TaskEntity
import com.mylife.efficiency.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow

/**
 * 任务 DAO。排序规则集中在此处，避免各页面各写一套：
 * 未完成优先 -> 有截止日优先且近的在前 -> 优先级高在前 -> 新建的在前。
 */
@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks
        ORDER BY CASE WHEN status = 'DONE' THEN 1 ELSE 0 END ASC,
                 CASE WHEN due_at IS NULL THEN 1 ELSE 0 END ASC,
                 due_at ASC,
                 priority DESC,
                 created_at DESC
        """,
    )
    fun observeAll(): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks WHERE category_id = :categoryId
        ORDER BY CASE WHEN status = 'DONE' THEN 1 ELSE 0 END ASC,
                 CASE WHEN due_at IS NULL THEN 1 ELSE 0 END ASC,
                 due_at ASC,
                 priority DESC
        """,
    )
    fun observeByCategory(categoryId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status != 'DONE' AND due_at >= :from AND due_at < :to ORDER BY due_at ASC, priority DESC")
    fun observeDueBetween(from: Long, to: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status != 'DONE' AND due_at IS NOT NULL AND due_at < :now ORDER BY due_at ASC")
    fun observeOverdue(now: Long): Flow<List<TaskEntity>>

    /** 只有开始时间的任务由日历补足显示时长。 */
    @Query("""SELECT * FROM tasks WHERE planned_start_at IS NOT NULL OR
        (repeat_kind != 'NONE' AND EXISTS (SELECT 1 FROM task_occurrences o
            WHERE o.task_id = tasks.id AND o.start_at IS NOT NULL))
        ORDER BY planned_start_at ASC""")
    fun observePlanned(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun findById(id: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entity: TaskEntity): Long

    @Insert
    suspend fun insertAll(entities: List<TaskEntity>): List<Long>

    @Update
    suspend fun update(entity: TaskEntity)

    @Query("UPDATE tasks SET status = :status, completed_at = :completedAt, updated_at = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: TaskStatus, completedAt: Long?, now: Long)

    @Query("SELECT * FROM task_occurrences")
    fun observeOccurrences(): Flow<List<TaskOccurrenceEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureOccurrence(row: TaskOccurrenceEntity)

    @Query("UPDATE task_occurrences SET completed_at = :at WHERE task_id = :id AND day = :day")
    suspend fun completeDay(id: Long, day: LocalDate, at: Instant?)

    @Query("DELETE FROM task_occurrences WHERE task_id = :id AND day = :day AND start_at IS NULL AND completed_at IS NULL")
    suspend fun pruneDay(id: Long, day: LocalDate)

    @Transaction
    suspend fun setOccurrenceDone(id: Long, day: LocalDate, at: Instant?) {
        if (at != null) ensureOccurrence(TaskOccurrenceEntity(id, day))
        completeDay(id, day, at)
        if (at == null) pruneDay(id, day)
    }

    @Query("UPDATE task_occurrences SET start_at = :start WHERE task_id = :id AND day = :day")
    suspend fun shiftDay(id: Long, day: LocalDate, start: Instant)

    @Transaction
    suspend fun moveOccurrence(id: Long, day: LocalDate, start: Instant) {
        ensureOccurrence(TaskOccurrenceEntity(id, day))
        shiftDay(id, day, start)
    }

    @Query("UPDATE tasks SET priority = :priority, updated_at = :now WHERE id = :id")
    suspend fun updatePriority(id: Long, priority: Priority, now: Instant)

    @Query("""UPDATE tasks SET planned_start_at = :start, planned_end_at = :end,
        due_at = :due, reminder_at = :reminder, updated_at = :now WHERE id = :id""")
    suspend fun moveTask(id: Long, start: Instant, end: Instant?, due: Instant?, reminder: Instant?, now: Instant)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * 区间内的任务完成情况。
     *
     * 口径：done = completed_at 落在区间内；
     * total = 区间内"完成过"或"到期时间落在区间内"的任务数（同一任务只算一次）。
     * 不把没有截止时间、也没完成的任务算进分母，否则完成率会被长期任务稀释成噪声。
     */
    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN completed_at >= :from AND completed_at < :to THEN 1 ELSE 0 END), 0) AS done,
            COALESCE(SUM(CASE WHEN (completed_at >= :from AND completed_at < :to)
                                OR (due_at >= :from AND due_at < :to) THEN 1 ELSE 0 END), 0) AS total
        FROM (
            SELECT completed_at, due_at FROM tasks WHERE repeat_kind = 'NONE'
            UNION ALL
            SELECT completed_at, NULL AS due_at FROM task_occurrences
        )
        """,
    )
    suspend fun completionStats(from: Long, to: Long): TaskCompletionRow
}
