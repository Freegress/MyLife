package com.mylife.efficiency

import com.mylife.efficiency.domain.model.CategoryIconKeys
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.domain.model.DefaultCategories
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 分类的静态资源目录测试：调色板与图标键是 UI 与数据层共用的约定，
 * 任何一个键写错都会让分类显示成回落的星星或透明色，所以这里锁死它们。
 */
class CategoryCatalogTest {

    @Test
    fun palette_entriesAreOpaqueArgb() {
        val all = CategoryPalette.all
        assertEquals(8, all.size)
        assertEquals(all.size, all.distinct().size)
        all.forEach { argb ->
            assertTrue("颜色 " + argb + " 必须是 32 位不透明 ARGB", argb ushr 24 == 0xFFL)
        }
        assertTrue(CategoryPalette.fallback in all)
    }

    @Test
    fun iconKeys_areUniqueAndNonBlank() {
        val all = CategoryIconKeys.all
        assertEquals(12, all.size)
        assertEquals(all.size, all.distinct().size)
        all.forEach { key -> assertTrue(key.isNotBlank()) }
        assertTrue(CategoryIconKeys.fallback in all)
    }

    @Test
    fun defaultCategories_coverThreeScenes() {
        val created = DefaultCategories.create(Instant.parse("2026-03-10T00:00:00Z"))
        assertEquals(3, created.size)
        assertEquals(listOf("工作", "生活", "学习"), created.map { it.name })
        assertEquals(listOf(0, 1, 2), created.map { it.sortOrder })
        assertEquals(created.size, created.map { it.colorArgb }.distinct().size)
        assertEquals(created.size, created.map { it.iconKey }.distinct().size)
    }
}
