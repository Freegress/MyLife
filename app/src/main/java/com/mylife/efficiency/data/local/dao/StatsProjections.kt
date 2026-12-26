package com.mylife.efficiency.data.local.dao

import androidx.room.ColumnInfo

/**
 * 统计用的投影结果。
 *
 * 这些类型只出现在 DAO 与仓库之间：UI 拿到的是领域模型里的聚合结果，
 * 到这里为止的"SQL 里算什么"必须写清楚，否则统计口径会飘。
 */

/** 区间内的任务完成情况。`done` = 区间内完成数，`total` = 区间内应做数（完成或到期）。 */
data class TaskCompletionRow(
    @ColumnInfo(name = "done") val done: Int,
    @ColumnInfo(name = "total") val total: Int,
)

/** 按分类聚合的已完成专注时长（秒）。`categoryId` 为 null 表示任务已删或没挂分类。 */
data class CategorySecondsRow(
    @ColumnInfo(name = "category_id") val categoryId: Long?,
    @ColumnInfo(name = "seconds") val seconds: Long,
)