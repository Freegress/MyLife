package com.mylife.efficiency.domain.model

import java.time.Instant
import java.time.ZoneId

/**
 * 日程条目（日历上的一块时间）。
 *
 * 与 Task 是两个概念：任务有"完成/未完成"，日程只关心"占用哪段时间"。
 * taskId 非空表示这块时间来自某个任务的排期。
 */
data class ScheduleEntry(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val startAt: Instant,
    val endAt: Instant,
    val allDay: Boolean = false,
    val location: String = "",
    val colorArgb: Long? = null,
    val repeat: Repeat = Repeat.none,
    val taskId: Long? = null,
    val categoryId: Long? = null,
    /**
     * 提醒时刻（绝对时间），null = 不提醒。
     *
     * 存绝对时间而不是"提前几分钟"：编辑日程时间时由编辑器重算，
     * 派生闹钟只看这个字段，不需要在提醒层再理解开始时间与偏移。
     */
    val reminderAt: Instant? = null,
    val createdAt: Instant,
) {
    init {
        require(!endAt.isBefore(startAt)) { "日程结束时间不能早于开始时间" }
    }

    /** 跨天判断：起止不在同一个本地日期上。 */
    fun crossesDays(zone: ZoneId): Boolean =
        startAt.atZone(zone).toLocalDate() != endAt.atZone(zone).toLocalDate()
}
