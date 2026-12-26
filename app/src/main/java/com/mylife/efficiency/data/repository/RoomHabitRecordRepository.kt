package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.HabitRecordDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.repository.HabitRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

internal class RoomHabitRecordRepository(private val dao: HabitRecordDao) : HabitRecordRepository {
    override fun observeByHabit(habitId: Long): Flow<List<HabitRecord>> =
        dao.observeByHabit(habitId).map { list -> list.map { it.toDomain() } }

    override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<HabitRecord>> =
        dao.observeBetween(from.toEpochDay(), to.toEpochDay()).map { list -> list.map { it.toDomain() } }

    override suspend fun get(habitId: Long, date: LocalDate): HabitRecord? =
        dao.findByHabitAndDate(habitId, date.toEpochDay())?.toDomain()

    override suspend fun listForHabit(habitId: Long, from: LocalDate, to: LocalDate): List<HabitRecord> =
        dao.listByHabitBetween(habitId, from.toEpochDay(), to.toEpochDay()).map { it.toDomain() }

    override suspend fun countDone(habitId: Long, from: LocalDate, to: LocalDate): Int =
        dao.countDone(habitId, from.toEpochDay(), to.toEpochDay())

    /**
     * 同一天已有记录时更新那一行（id 稳定），否则插入新行。
     * 唯一索引 (habit_id, date) 是最后一道防线，防止并发插入重复打卡。
     */
    override suspend fun upsert(record: HabitRecord): Long {
        val existing = dao.findByHabitAndDate(record.habitId, record.date.toEpochDay())
        val now = Instant.now().toEpochMilli()
        return if (existing == null) {
            dao.insert(record.copy(createdAt = record.createdAt, updatedAt = Instant.ofEpochMilli(now)).toEntity())
        } else {
            dao.update(
                record.copy(
                    id = existing.id,
                    createdAt = Instant.ofEpochMilli(existing.createdAt),
                    updatedAt = Instant.ofEpochMilli(now),
                ).toEntity(),
            )
            existing.id
        }
    }

    override suspend fun delete(habitId: Long, date: LocalDate) = dao.deleteByHabitAndDate(habitId, date.toEpochDay())
}
