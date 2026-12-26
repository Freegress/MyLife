package com.mylife.efficiency.domain.repository

import com.mylife.efficiency.domain.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>

    suspend fun count(): Int

    suspend fun get(id: Long): Category?

    suspend fun create(category: Category): Long

    suspend fun update(category: Category)

    /**
     * 删除分类。关联任务/习惯不会被删除，其 categoryId 被置空（未分类）。
     */
    suspend fun delete(id: Long)
}
