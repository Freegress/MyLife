package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.RepeatKind

/** 习惯定义表。删除分类时 category_id 置 NULL，习惯本身保留。 */
@Entity(
    tableName = "habits",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("category_id"), Index("archived")],
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "record_type") val recordType: HabitRecordType = HabitRecordType.CHECK,
    @ColumnInfo(name = "target_value") val targetValue: Double = 1.0,
    val unit: String = "",
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    @ColumnInfo(name = "icon_key") val iconKey: String = "",
    @ColumnInfo(name = "color_argb") val colorArgb: Long = 0xFF6FD3B4,
    @ColumnInfo(name = "repeat_kind") val repeatKind: RepeatKind = RepeatKind.DAILY,
    @ColumnInfo(name = "repeat_days_mask") val repeatDaysMask: Int = 0,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    val archived: Boolean = false,
    /** 每天的提醒时刻（0..1439 分钟），NULL = 不提醒。 */
    @ColumnInfo(name = "reminder_minutes_of_day") val reminderMinutesOfDay: Int? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
