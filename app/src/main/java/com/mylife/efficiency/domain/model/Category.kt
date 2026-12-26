package com.mylife.efficiency.domain.model

import java.time.Instant

/** 分类归属：任务分类、习惯分类，或两者共用。 */
enum class CategoryType {
    TASK,
    HABIT,
    BOTH,
}

/**
 * 分类。删除分类是"解除归属"而不是"删数据"：关联任务/习惯的 categoryId 会被置空。
 */
data class Category(
    val id: Long = 0L,
    val name: String,
    val iconKey: String = "",
    /** ARGB 颜色值，0xAARRGGBB 形式。 */
    val colorArgb: Long = 0xFF6FD3B4,
    val sortOrder: Int = 0,
    val type: CategoryType = CategoryType.BOTH,
    val createdAt: Instant,
)
