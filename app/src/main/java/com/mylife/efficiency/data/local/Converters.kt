package com.mylife.efficiency.data.local

import androidx.room.TypeConverter
import com.mylife.efficiency.domain.model.Priority
import java.time.Instant
import java.time.LocalDate

/**
 * 只处理 Room 无法内建映射的类型：
 * - Instant  <-> 毫秒时间戳（时刻）
 * - LocalDate <-> epochDay（本地日期，见 ADR-015）
 * - Priority <-> rank 整数（保证 SQL 能按优先级排序）
 *
 * 其余 enum 由 Room 内建转换（按 name 存字符串）。
 */
class Converters {
    @TypeConverter
    fun instantToEpochMilli(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMilliToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun localDateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun priorityToRank(value: Priority): Int = value.rank

    @TypeConverter
    fun rankToPriority(value: Int): Priority = Priority.fromRank(value)
}
