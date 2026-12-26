package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mylife.efficiency.data.local.entity.HabitRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitRecordDao {
    @Query("SELECT * FROM habit_records WHERE habit_id = :habitId ORDER BY date DESC")
    fun observeByHabit(habitId: Long): Flow<List<HabitRecordEntity>>

    /** 区间为 [fromEpochDay, toEpochDay]，闭区间。 */
    @Query("SELECT * FROM habit_records WHERE date >= :fromEpochDay AND date <= :toEpochDay ORDER BY date ASC")
    fun observeBetween(fromEpochDay: Long, toEpochDay: Long): Flow<List<HabitRecordEntity>>

    @Query("SELECT * FROM habit_records WHERE habit_id = :habitId AND date = :epochDay LIMIT 1")
    suspend fun findByHabitAndDate(habitId: Long, epochDay: Long): HabitRecordEntity?

    @Query("SELECT * FROM habit_records WHERE habit_id = :habitId AND date >= :fromEpochDay AND date <= :toEpochDay ORDER BY date ASC")
    suspend fun listByHabitBetween(habitId: Long, fromEpochDay: Long, toEpochDay: Long): List<HabitRecordEntity>

    @Query("SELECT COUNT(*) FROM habit_records WHERE habit_id = :habitId AND status = 'DONE' AND date >= :fromEpochDay AND date <= :toEpochDay")
    suspend fun countDone(habitId: Long, fromEpochDay: Long, toEpochDay: Long): Int

    @Insert
    suspend fun insert(entity: HabitRecordEntity): Long

    @Update
    suspend fun update(entity: HabitRecordEntity)

    @Query("DELETE FROM habit_records WHERE habit_id = :habitId AND date = :epochDay")
    suspend fun deleteByHabitAndDate(habitId: Long, epochDay: Long)
}
