package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.ReminderKind

/**
 * 提醒台账（派生数据，见 [com.mylife.efficiency.domain.model.Reminder]）。
 *
 * (kind, target_id) 唯一：同一个目标同一时刻只会有一条提醒，
 * 改时间就是覆盖，不会在系统里叠出多个闹钟。
 * 不加外键——任务/日程/习惯被删时由 ReminderSync 清理孤儿记录，
 * 这样这张表可以整表重建而不影响业务数据。
 */
@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["kind", "target_id"], unique = true),
        Index("trigger_at"),
    ],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: ReminderKind,
    @ColumnInfo(name = "target_id") val targetId: Long,
    @ColumnInfo(name = "trigger_at") val triggerAt: Long,
    val title: String,
    val body: String = "",
    val enabled: Boolean = true,
    @ColumnInfo(name = "repeats_daily") val repeatsDaily: Boolean = false,
    @ColumnInfo(name = "minutes_of_day") val minutesOfDay: Int? = null,
)