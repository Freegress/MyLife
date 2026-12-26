package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import java.time.Instant
import java.time.LocalDate

/** 只保存偏离重复模板的日期，完成和调时互不覆盖。 */
@Entity(
    tableName = "task_occurrences",
    primaryKeys = ["task_id", "day"],
    foreignKeys = [ForeignKey(
        entity = TaskEntity::class, parentColumns = ["id"], childColumns = ["task_id"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class TaskOccurrenceEntity(
    @ColumnInfo(name = "task_id") val taskId: Long,
    val day: LocalDate,
    @ColumnInfo(name = "completed_at") val completedAt: Instant? = null,
    @ColumnInfo(name = "start_at") val startAt: Instant? = null,
)
