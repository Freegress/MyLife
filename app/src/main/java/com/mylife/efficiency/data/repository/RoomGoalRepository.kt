package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.GoalDao
import com.mylife.efficiency.data.local.entity.GoalHabitLinkEntity
import com.mylife.efficiency.data.local.entity.GoalTaskLinkEntity
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalHabitLink
import com.mylife.efficiency.domain.model.GoalTaskLink
import com.mylife.efficiency.domain.repository.GoalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

internal class RoomGoalRepository(private val dao: GoalDao) : GoalRepository {
    override fun observeActive(): Flow<List<Goal>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeAll(): Flow<List<Goal>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun get(id: Long): Goal? = dao.findById(id)?.toDomain()

    override suspend fun create(goal: Goal): Long = dao.insert(goal.toEntity())

    override suspend fun update(goal: Goal) = dao.update(goal.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun linkTasks(links: List<GoalTaskLink>) =
        dao.linkTasks(links.map { GoalTaskLinkEntity(it.goalId, it.taskId) })

    override suspend fun linkHabits(links: List<GoalHabitLink>) =
        dao.linkHabits(links.map { GoalHabitLinkEntity(it.goalId, it.habitId) })

    override fun observeTaskIds(goalId: Long): Flow<List<Long>> = dao.observeTaskIds(goalId)

    override fun observeHabitIds(goalId: Long): Flow<List<Long>> = dao.observeHabitIds(goalId)

    override suspend fun unlinkTask(goalId: Long, taskId: Long) = dao.unlinkTask(goalId, taskId)

    override suspend fun unlinkHabit(goalId: Long, habitId: Long) = dao.unlinkHabit(goalId, habitId)

    override suspend fun countCompletedTasks(goalId: Long, from: Instant?, to: Instant?): Int =
        dao.countCompletedTasks(goalId, from?.toEpochMilli(), to?.toEpochMilli())

    override suspend fun countDoneHabitRecords(goalId: Long, from: LocalDate, to: LocalDate): Int =
        dao.countDoneHabitRecords(goalId, from.toEpochDay(), to.toEpochDay())
}
