package com.mylife.efficiency.ui.screens.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.domain.model.CategoryType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryUiState(
    val categories: List<Category> = emptyList(),
    /** 每个分类下的任务数，用于删除确认时告诉用户会影响多少条任务。 */
    val taskCounts: Map<Long, Int> = emptyMap(),
    val loading: Boolean = true,
)

/**
 * 分类管理。删除策略：任务/习惯保留，categoryId 置空（外键 ON DELETE SET NULL），
 * 所以这里不需要"迁移任务"的逻辑，只需要把影响范围告诉用户。
 */
class CategoryViewModel(container: AppContainer) : ViewModel() {

    private val categoryRepository = container.categoryRepository
    private val taskRepository = container.taskRepository
    private val clock = container.clock

    val uiState: StateFlow<CategoryUiState> = combine(
        categoryRepository.observeAll(),
        taskRepository.observeAll(),
    ) { categories, tasks ->
        CategoryUiState(
            categories = categories,
            taskCounts = tasks.filter { it.categoryId != null }
                .groupingBy { it.categoryId!! }
                .eachCount(),
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoryUiState(),
    )

    fun create(name: String, iconKey: String, colorArgb: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = uiState.value.categories
            categoryRepository.create(
                Category(
                    id = 0,
                    name = trimmed,
                    iconKey = iconKey,
                    colorArgb = colorArgb,
                    sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    type = CategoryType.BOTH,
                    createdAt = clock.instant(),
                ),
            )
        }
    }

    fun update(category: Category, name: String, iconKey: String, colorArgb: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            categoryRepository.update(
                category.copy(name = trimmed, iconKey = iconKey, colorArgb = colorArgb),
            )
        }
    }

    fun delete(category: Category) {
        viewModelScope.launch { categoryRepository.delete(category.id) }
    }

    /** 新建分类时的默认颜色：取当前没被用过的第一个调色板颜色。 */
    fun suggestedColor(existing: List<Category>): Long {
        val used = existing.map { it.colorArgb }.toSet()
        return CategoryPalette.all.firstOrNull { it !in used } ?: CategoryPalette.fallback
    }
}
