package com.mylife.efficiency.domain.model

import java.time.Instant

/**
 * 首次启动时写入的分类。
 *
 * 注意：这不是"演示数据"，而是**默认分类**——用户可以改名、改色、删除，
 * 与 00 号文档"不默认注入演示任务/习惯"的要求不冲突：
 * 空数据库里放三个分类，是为了让"分类"这个功能第一次打开就能用，而不是让首页看起来有数据。
 */
object DefaultCategories {

    fun create(now: Instant): List<Category> = listOf(
        Category(
            id = 0,
            name = "工作",
            iconKey = CategoryIconKeys.BUILD,
            colorArgb = CategoryPalette.MINT,
            sortOrder = 0,
            type = CategoryType.BOTH,
            createdAt = now,
        ),
        Category(
            id = 0,
            name = "生活",
            iconKey = CategoryIconKeys.HOME,
            colorArgb = CategoryPalette.BLUE,
            sortOrder = 1,
            type = CategoryType.BOTH,
            createdAt = now,
        ),
        Category(
            id = 0,
            name = "学习",
            iconKey = CategoryIconKeys.STAR,
            colorArgb = CategoryPalette.AMBER,
            sortOrder = 2,
            type = CategoryType.BOTH,
            createdAt = now,
        ),
    )
}
