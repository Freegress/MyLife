package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.domain.model.TaskStatus

/**
 * 任务表。
 *
 * 删除策略：category 被删时本表 category_id 置 NULL（任务保留，转为"未分类"）。
 * priority 以 rank 整数存储，便于 SQL 直接按优先级排序。
 */
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("category_id"),
        Index("due_at"),
        Index("status"),
    ],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val status: TaskStatus = TaskStatus.TODO,
    val priority: Priority = Priority.MEDIUM,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "due_at") val dueAt: Long? = null,
    @ColumnInfo(name = "planned_start_at") val plannedStartAt: Long? = null,
    @ColumnInfo(name = "planned_end_at") val plannedEndAt: Long? = null,
    @ColumnInfo(name = "estimated_minutes") val estimatedMinutes: Int? = null,
    @ColumnInfo(name = "actual_seconds") val actualSeconds: Long = 0L,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "repeat_kind") val repeatKind: RepeatKind = RepeatKind.NONE,
    @ColumnInfo(name = "repeat_days_mask") val repeatDaysMask: Int = 0,
    @ColumnInfo(name = "reminder_at") val reminderAt: Long? = null,
    @ColumnInfo(name = "icon_key") val iconKey: String? = null,
    @ColumnInfo(name = "color_argb") val colorArgb: Long? = null,
)
