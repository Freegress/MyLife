package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.HabitStatus

/**
 * 打卡记录表。
 *
 * date 存 epochDay（本地日期），不放时间戳：这样跨时区不会把打卡挪到别的日子。
 * (habit_id, date) 唯一，重复打卡靠 upsert 覆盖。
 * 习惯被删除时记录级联删除——没有习惯的打卡记录没有意义。
 */
@Entity(
    tableName = "habit_records",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habit_id", "date"], unique = true), Index("date")],
)
data class HabitRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "habit_id") val habitId: Long,
    /** 本地日期，存 LocalDate.toEpochDay() */
    val date: Long,
    val value: Double = 0.0,
    val status: HabitStatus = HabitStatus.DONE,
    val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
