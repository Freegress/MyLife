package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mylife.efficiency.data.local.entity.GoalEntity
import com.mylife.efficiency.data.local.entity.GoalHabitLinkEntity
import com.mylife.efficiency.data.local.entity.GoalTaskLinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE status != 'ARCHIVED' ORDER BY created_at DESC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY status ASC, created_at DESC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun findById(id: Long): GoalEntity?

    @Insert
    suspend fun insert(entity: GoalEntity): Long

    @Update
    suspend fun update(entity: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun linkTasks(links: List<GoalTaskLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun linkHabits(links: List<GoalHabitLinkEntity>)

    @Query("SELECT task_id FROM goal_task_links WHERE goal_id = :goalId")
    fun observeTaskIds(goalId: Long): Flow<List<Long>>

    @Query("SELECT habit_id FROM goal_habit_links WHERE goal_id = :goalId")
    fun observeHabitIds(goalId: Long): Flow<List<Long>>

    @Query("DELETE FROM goal_task_links WHERE goal_id = :goalId AND task_id = :taskId")
    suspend fun unlinkTask(goalId: Long, taskId: Long)

    @Query("DELETE FROM goal_habit_links WHERE goal_id = :goalId AND habit_id = :habitId")
    suspend fun unlinkHabit(goalId: Long, habitId: Long)

    /** 关联任务的完成数（目标进度由规则计算，不存百分比）。 */
    @Query(
        """
        SELECT COUNT(*) FROM (
            SELECT id, completed_at FROM tasks WHERE status = 'DONE' AND repeat_kind = 'NONE'
            UNION ALL
            SELECT task_id, completed_at FROM task_occurrences WHERE completed_at IS NOT NULL
        ) t
        INNER JOIN goal_task_links l ON l.task_id = t.id
        WHERE l.goal_id = :goalId
          AND (:fromMillis IS NULL OR t.completed_at >= :fromMillis)
          AND (:toMillis IS NULL OR t.completed_at < :toMillis)
        """,
    )
    suspend fun countCompletedTasks(goalId: Long, fromMillis: Long?, toMillis: Long?): Int

    /** 关联习惯在区间内的达成次数（区间为本地日期 epochDay，闭区间）。 */
    @Query(
        """
        SELECT COUNT(*) FROM habit_records r
        INNER JOIN goal_habit_links l ON l.habit_id = r.habit_id
        WHERE l.goal_id = :goalId AND r.status = 'DONE'
          AND r.date >= :fromEpochDay AND r.date <= :toEpochDay
        """,
    )
    suspend fun countDoneHabitRecords(goalId: Long, fromEpochDay: Long, toEpochDay: Long): Int
}
