package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.ReminderDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.Reminder
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class RoomReminderRepository(private val dao: ReminderDao) : ReminderRepository {
    override fun observeAll(): Flow<List<Reminder>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun all(): List<Reminder> = dao.all().map { it.toDomain() }

    override suspend fun upcoming(now: Instant): List<Reminder> =
        dao.upcoming(now.toEpochMilli()).map { it.toDomain() }

    override suspend fun upsert(reminder: Reminder): Long = dao.upsert(reminder.toEntity())

    override suspend fun deleteByTarget(kind: ReminderKind, targetId: Long) =
        dao.deleteByTarget(kind, targetId)

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun deleteAll() = dao.deleteAll()
}