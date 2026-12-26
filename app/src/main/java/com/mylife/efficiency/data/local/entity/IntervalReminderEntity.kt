package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 定时提醒（见 [com.mylife.efficiency.domain.model.IntervalReminder]）。
 *
 * 与 reminders 台账不同，这是用户数据而不是派生数据：
 * 删掉它就等于删掉用户的设置，必须真正落库。
 */
@Entity(tableName = "interval_reminders")
data class IntervalReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String = "",
    @ColumnInfo(name = "interval_minutes") val intervalMinutes: Int,
    @ColumnInfo(name = "anchor_at") val anchorAt: Long,
    val enabled: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)