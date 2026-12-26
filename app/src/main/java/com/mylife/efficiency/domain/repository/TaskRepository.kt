package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import com.mylife.efficiency.domain.model.Priority
import java.time.Clock
import java.time.LocalDate
import java.time.Instant

/**
 * 任务仓库。领域层只认 [Task]，看不到 Room 的任何类型。
 * 所有观察型查询返回 Flow，写入为 suspend，UI 不手动刷新。
 */
/** 区间内的任务完成情况。total 是分母，done 是分子。 */
data class TaskCompletion(val done: Int, val total: Int) {
    val rate: Float get() = if (total <= 0) 0f else done.toFloat() / total
}

interface TaskRepository {
    fun observeAll(): Flow<List<Task>>

    fun observeByCategory(categoryId: Long): Flow<List<Task>>

    /** 截止时间落在 [from, to) 内且未完成的任务。 */
    fun observeDueBetween(from: Instant, to: Instant): Flow<List<Task>>

    fun observeOverdue(now: Instant): Flow<List<Task>>

    /** 已排期（有计划开始时间）的任务，日历时间轴用它。 */
    fun observePlanned(): Flow<List<Task>>

    suspend fun get(id: Long): Task?

    suspend fun count(): Int

    suspend fun create(task: Task): Long

    suspend fun update(task: Task)

    /** 完成/取消完成。completedAt 为 null 表示取消完成。 */
    suspend fun setStatus(id: Long, status: TaskStatus, completedAt: Instant?)

    suspend fun setOccurrenceDone(id: Long, date: LocalDate, completedAt: Instant?)

    suspend fun updatePriority(id: Long, priority: Priority, now: Instant)

    suspend fun move(task: Task, start: Instant, now: Instant)

    suspend fun delete(id: Long)

    /** 区间内完成情况，口径见 [TaskDao.completionStats]。 */
    suspend fun completionStats(from: Instant, to: Instant): TaskCompletion
}

suspend fun TaskRepository.mark(task: Task, done: Boolean, clock: Clock) {
    val at = if (done) clock.instant() else null
    if (task.repeat.isRepeating) {
        setOccurrenceDone(task.id, task.occurrenceDate ?: LocalDate.now(clock), at)
    } else {
        setStatus(task.id, if (done) TaskStatus.DONE else TaskStatus.TODO, at)
    }
}
