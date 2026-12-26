package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus

/** 目标表。进度不落库，由关联任务/习惯统计得出。 */
@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("category_id"), Index("status")],
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val source: GoalProgressSource = GoalProgressSource.TASK_COUNT,
    @ColumnInfo(name = "target_value") val targetValue: Double = 1.0,

    /** MANUAL_VALUE 口径下用户手动维护的当前值（v2 新增）。 */
    @ColumnInfo(name = "manual_value", defaultValue = "0.0") val manualValue: Double = 0.0,
    val unit: String = "",
    val period: GoalPeriod = GoalPeriod.WEEK,
    /** 本地日期 epochDay */
    @ColumnInfo(name = "start_date") val startDate: Long,
    @ColumnInfo(name = "end_date") val endDate: Long? = null,
    val status: GoalStatus = GoalStatus.ACTIVE,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** 目标与任务关联。目标或任务任一被删，关联行级联删除。 */
@Entity(
    tableName = "goal_task_links",
    primaryKeys = ["goal_id", "task_id"],
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("task_id")],
)
data class GoalTaskLinkEntity(
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "task_id") val taskId: Long,
)

/** 目标与习惯关联。 */
@Entity(
    tableName = "goal_habit_links",
    primaryKeys = ["goal_id", "habit_id"],
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habit_id")],
)
data class GoalHabitLinkEntity(
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "habit_id") val habitId: Long,
)
