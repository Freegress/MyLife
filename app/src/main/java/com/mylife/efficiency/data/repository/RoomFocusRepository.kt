package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.FocusDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import com.mylife.efficiency.domain.repository.FocusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal class RoomFocusRepository(private val dao: FocusDao) : FocusRepository {
    override fun observeRecent(limit: Int): Flow<List<FocusSession>> =
        dao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeStartedBetween(from: Instant, to: Instant): Flow<List<FocusSession>> =
        dao.observeStartedBetween(from.toEpochMilli(), to.toEpochMilli())
            .map { list -> list.map { it.toDomain() } }

    override fun observeByTask(taskId: Long): Flow<List<FocusSession>> =
        dao.observeByTask(taskId).map { list -> list.map { it.toDomain() } }

    override suspend fun get(id: Long): FocusSession? = dao.findById(id)?.toDomain()

    override suspend fun active(): FocusSession? = dao.findActive()?.toDomain()

    override suspend fun start(session: FocusSession): Long = dao.insert(session.toEntity())

    override suspend fun updateTarget(id: Long, seconds: Int?): Boolean =
        dao.updateTarget(id, seconds) == 1

    override suspend fun updateProgress(
        id: Long,
        status: FocusStatus,
        elapsedSeconds: Long,
        segmentStartedAt: Instant?,
    ) = dao.updateProgress(id, status, elapsedSeconds, segmentStartedAt?.toEpochMilli())

    override suspend fun finish(
        id: Long,
        status: FocusStatus,
        endedAt: Instant,
        elapsedSeconds: Long,
    ) = dao.finish(id, status, endedAt.toEpochMilli(), elapsedSeconds)

    override suspend fun totalCompletedSeconds(from: Instant, to: Instant): Long =
        dao.totalCompletedSeconds(from.toEpochMilli(), to.toEpochMilli())

    override suspend fun completedSecondsByCategory(from: Instant, to: Instant): Map<Long?, Long> =
        dao.completedSecondsByCategory(from.toEpochMilli(), to.toEpochMilli())
            .associate { row -> row.categoryId to row.seconds }
}
