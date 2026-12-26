package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.ScheduleDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.repository.ScheduleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class RoomScheduleRepository(private val dao: ScheduleDao) : ScheduleRepository {
    override fun observeOverlapping(from: Instant, to: Instant): Flow<List<ScheduleEntry>> =
        dao.observeOverlapping(from.toEpochMilli(), to.toEpochMilli()).map { list -> list.map { it.toDomain() } }

    override fun observeAll(): Flow<List<ScheduleEntry>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeByTask(taskId: Long): Flow<List<ScheduleEntry>> =
        dao.observeByTask(taskId).map { list -> list.map { it.toDomain() } }

    override suspend fun get(id: Long): ScheduleEntry? = dao.findById(id)?.toDomain()

    override suspend fun create(entry: ScheduleEntry): Long = dao.insert(entry.toEntity())

    override suspend fun update(entry: ScheduleEntry) = dao.update(entry.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}
