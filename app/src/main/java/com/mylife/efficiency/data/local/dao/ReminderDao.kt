package com.mylife.efficiency.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mylife.efficiency.data.local.entity.ReminderEntity
import com.mylife.efficiency.domain.model.ReminderKind
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY trigger_at ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY trigger_at ASC")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE enabled = 1 AND trigger_at > :now ORDER BY trigger_at ASC")
    suspend fun upcoming(now: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE kind = :kind AND target_id = :targetId LIMIT 1")
    suspend fun findByTarget(kind: ReminderKind, targetId: Long): ReminderEntity?

    /** (kind, target_id) 唯一，插入即覆盖，保证同一目标只有一条闹钟。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderEntity): Long

    @Delete
    suspend fun delete(entity: ReminderEntity)

    @Query("DELETE FROM reminders WHERE kind = :kind AND target_id = :targetId")
    suspend fun deleteByTarget(kind: ReminderKind, targetId: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}