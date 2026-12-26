package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mylife.efficiency.data.local.entity.ScheduleEntryEntity
import kotlinx.coroutines.flow.Flow

/**
 * 日程 DAO。
 *
 * 区间查询用"有重叠"语义：end_at > from AND start_at < to，
 * 这样 22:00 到次日 02:00 的跨天日程在两天的视图里都会出现。
 */
@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_entries WHERE end_at > :from AND start_at < :to ORDER BY start_at ASC, all_day DESC")
    fun observeOverlapping(from: Long, to: Long): Flow<List<ScheduleEntryEntity>>

    /** 全量日程。日历需要展开重复规则，所以按天取窗口不够用，改为整体观察（个人级数据量）。 */
    @Query("SELECT * FROM schedule_entries ORDER BY start_at ASC, all_day DESC")
    fun observeAll(): Flow<List<ScheduleEntryEntity>>

    @Query("SELECT * FROM schedule_entries WHERE task_id = :taskId ORDER BY start_at ASC")
    fun observeByTask(taskId: Long): Flow<List<ScheduleEntryEntity>>

    @Query("SELECT * FROM schedule_entries WHERE id = :id")
    suspend fun findById(id: Long): ScheduleEntryEntity?

    @Insert
    suspend fun insert(entity: ScheduleEntryEntity): Long

    @Update
    suspend fun update(entity: ScheduleEntryEntity)

    @Query("DELETE FROM schedule_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}
