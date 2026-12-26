package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.TaskDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import com.mylife.efficiency.domain.repository.TaskCompletion
import com.mylife.efficiency.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import com.mylife.efficiency.data.local.entity.TaskEntity
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.TaskOccurrence
import com.mylife.efficiency.domain.model.movedTo
import java.time.LocalDate
import java.time.Instant

internal class RoomTaskRepository(private val dao: TaskDao) : TaskRepository {
    private fun Flow<List<TaskEntity>>.withOccurrences() = combine(dao.observeOccurrences()) { rows, changes ->
        val byTask = changes.groupBy { it.taskId }
        rows.map { row ->
            val task = row.toDomain()
            if (!task.repeat.isRepeating) task else task.copy(
                occurrences = byTask[row.id].orEmpty().associate { it.day to TaskOccurrence(it.completedAt, it.startAt) },
            )
        }
    }

    override fun observeAll(): Flow<List<Task>> = dao.observeAll().withOccurrences()

    override fun observeByCategory(categoryId: Long): Flow<List<Task>> =
        dao.observeByCategory(categoryId).withOccurrences()

    override fun observeDueBetween(from: Instant, to: Instant): Flow<List<Task>> =
        dao.observeDueBetween(from.toEpochMilli(), to.toEpochMilli()).withOccurrences()

    override fun observeOverdue(now: Instant): Flow<List<Task>> =
        dao.observeOverdue(now.toEpochMilli()).withOccurrences()

    override fun observePlanned(): Flow<List<Task>> =
        dao.observePlanned().withOccurrences()

    override suspend fun get(id: Long): Task? = dao.findById(id)?.toDomain()

    override suspend fun count(): Int = dao.count()

    override suspend fun create(task: Task): Long = dao.insert(task.toEntity())

    override suspend fun update(task: Task) = dao.update(task.toEntity())

    override suspend fun setStatus(id: Long, status: TaskStatus, completedAt: Instant?) {
        dao.updateStatus(id, status, completedAt?.toEpochMilli(), Instant.now().toEpochMilli())
    }

    override suspend fun setOccurrenceDone(id: Long, date: LocalDate, completedAt: Instant?) =
        dao.setOccurrenceDone(id, date, completedAt)

    override suspend fun updatePriority(id: Long, priority: Priority, now: Instant) =
        dao.updatePriority(id, priority, now)

    override suspend fun move(task: Task, start: Instant, now: Instant) {
        if (task.repeat.isRepeating) {
            dao.moveOccurrence(task.id, requireNotNull(task.occurrenceDate), start)
        } else {
            val moved = task.movedTo(start)
            dao.moveTask(task.id, start, moved.plannedEndAt, moved.dueAt, moved.reminderAt, now)
        }
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun completionStats(from: Instant, to: Instant): TaskCompletion {
        val row = dao.completionStats(from.toEpochMilli(), to.toEpochMilli())
        return TaskCompletion(done = row.done, total = row.total)
    }
}
