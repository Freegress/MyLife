package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mylife.efficiency.data.local.entity.IntervalReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IntervalReminderDao {
    @Query("SELECT * FROM interval_reminders ORDER BY created_at ASC")
    fun observeAll(): Flow<List<IntervalReminderEntity>>

    @Query("SELECT * FROM interval_reminders ORDER BY created_at ASC")
    suspend fun all(): List<IntervalReminderEntity>

    @Query("SELECT * FROM interval_reminders WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): IntervalReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: IntervalReminderEntity): Long

    @Update
    suspend fun update(entity: IntervalReminderEntity)

    @Delete
    suspend fun delete(entity: IntervalReminderEntity)

    @Query("DELETE FROM interval_reminders WHERE id = :id")
    suspend fun deleteById(id: Long)
}