package com.mylife.efficiency.data.local

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant

/**
 * 实体与领域模型的双向映射。
 * 只要这里保持恒等，Repository 的其它逻辑就不需要关心列名与类型的差异。
 */
class MappersTest {

    private val now = Instant.ofEpochMilli(1_793_260_800_000L)

    @Test
    fun `task survives entity round trip`() {
        val task = Task(
            id = 7L,
            title = "写阶段 2 数据层",
            description = "实体 + DAO + 仓库",
            status = TaskStatus.DOING,
            priority = Priority.URGENT,
            categoryId = 3L,
            createdAt = now,
            updatedAt = now,
            dueAt = now.plusSeconds(3600),
            plannedStartAt = now,
            plannedEndAt = now.plusSeconds(1800),
            estimatedMinutes = 45,
            actualSeconds = 120L,
            completedAt = null,
            repeat = Repeat.weekly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            reminderAt = now.plusSeconds(600),
        )

        assertEquals(task, task.toEntity().toDomain())
    }

    @Test
    fun `habit keeps repeat mask and target value`() {
        val habit = Habit(
            id = 2L,
            name = "阅读",
            targetValue = 30.0,
            unit = "分钟",
            repeat = Repeat.weekly(DayOfWeek.SATURDAY),
            createdAt = now,
        )

        val roundTripped = habit.toEntity().toDomain()
        assertEquals(habit, roundTripped)
        assertEquals(0b100000, roundTripped.repeat.daysMask)
    }

    @Test
    fun `null columns stay null after mapping`() {
        val task = Task(title = "无截止日", createdAt = now, updatedAt = now)
        val entity = task.toEntity()

        assertEquals(null, entity.dueAt)
        assertEquals(null, entity.categoryId)
        assertEquals(task, entity.toDomain())
    }
}
