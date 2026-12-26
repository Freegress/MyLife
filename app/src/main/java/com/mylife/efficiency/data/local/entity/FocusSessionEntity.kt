package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.FocusStatus

/** 专注计时表。任务被删时 task_id 置 NULL，专注记录保留用于统计。 */
@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("task_id"), Index("started_at")],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "task_id") val taskId: Long? = null,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    @ColumnInfo(name = "planned_seconds") val plannedSeconds: Int? = null,
    val status: FocusStatus = FocusStatus.RUNNING,
    val note: String = "",
    @ColumnInfo(name = "elapsed_seconds") val elapsedSeconds: Long = 0L,
    @ColumnInfo(name = "segment_started_at") val segmentStartedAt: Long? = null,
)
