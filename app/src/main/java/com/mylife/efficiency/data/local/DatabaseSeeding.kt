package com.mylife.efficiency.data.local

import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mylife.efficiency.domain.model.DefaultCategories
import java.time.Instant

/**
 * 建库时一次性写入的内容。
 *
 * 为什么放在 Room 的 `onCreate` 回调里，而不是每次启动检查"分类表是否为空"：
 * 后者会在用户把默认分类**全部删掉**之后，下次冷启动又把它们塞回去——
 * 用户删了，App 又给加回来，是"数据复活"，比没有默认分类更让人恼火。
 * `onCreate` 只在数据库文件第一次创建时执行，语义正好是"初始化这一次"。
 *
 * 注意：这里直接写表，不走 Repository——建库回调发生时 DAO 尚未就绪，
 * 而且迁移/建立阶段的 SQL 属于数据层内部实现，不应该被业务代码看见。
 */
internal object DatabaseSeeding {

    /** 表名与列名必须与 [com.mylife.efficiency.data.local.entity.CategoryEntity] 一致。 */
    private const val TABLE_CATEGORIES = "categories"

    /**
     * 写入默认分类（工作 / 生活 / 学习）。已存在同名记录时跳过，保证可重复执行。
     */
    fun seedDefaultCategories(db: SupportSQLiteDatabase, now: Instant) {
        DefaultCategories.create(now).forEach { category ->
            if (categoryExists(db, category.name)) return@forEach
            val values = ContentValues().apply {
                put("name", category.name)
                put("icon_key", category.iconKey)
                put("color_argb", category.colorArgb)
                put("sort_order", category.sortOrder)
                put("type", category.type.name)
                put("created_at", category.createdAt.toEpochMilli())
            }
            db.insert(TABLE_CATEGORIES, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE, values)
        }
    }

    private fun categoryExists(db: SupportSQLiteDatabase, name: String): Boolean =
        db.query(
            "SELECT 1 FROM $TABLE_CATEGORIES WHERE name = ? LIMIT 1",
            arrayOf(name),
        ).use { it.moveToFirst() }
}