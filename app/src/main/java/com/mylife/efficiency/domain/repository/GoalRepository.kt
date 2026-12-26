package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalHabitLink
import com.mylife.efficiency.domain.model.GoalTaskLink
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

interface GoalRepository {
    fun observeActive(): Flow<List<Goal>>

    fun observeAll(): Flow<List<Goal>>

    suspend fun get(id: Long): Goal?

    suspend fun create(goal: Goal): Long

    suspend fun update(goal: Goal)

    suspend fun delete(id: Long)

    suspend fun linkTasks(links: List<GoalTaskLink>)

    suspend fun linkHabits(links: List<GoalHabitLink>)

    fun observeTaskIds(goalId: Long): Flow<List<Long>>

    fun observeHabitIds(goalId: Long): Flow<List<Long>>

    suspend fun unlinkTask(goalId: Long, taskId: Long)

    suspend fun unlinkHabit(goalId: Long, habitId: Long)

    /** 关联任务的完成数；时间区间为可选的半开区间。 */
    suspend fun countCompletedTasks(goalId: Long, from: Instant?, to: Instant?): Int

    /** 关联习惯在闭区间内的达成次数。 */
    suspend fun countDoneHabitRecords(goalId: Long, from: LocalDate, to: LocalDate): Int
}
