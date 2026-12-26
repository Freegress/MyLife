package com.mylife.efficiency.ui.screens.tasks

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.util.localDates
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.repository.mark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import com.mylife.efficiency.domain.model.anchorDate
import java.time.LocalDate

enum class TaskFilter(@param:StringRes val labelRes: Int) {
    ALL(R.string.task_filter_all),
    TODAY(R.string.task_filter_today),
    WEEK(R.string.task_filter_week),
    DONE(R.string.task_filter_done),
    UNDONE(R.string.task_filter_undone),
}

/** 顶部两个 tab：单次任务 / 重复任务。 */
enum class TaskKindTab(@param:StringRes val labelRes: Int) {
    SINGLE(R.string.task_tab_single),
    REPEATING(R.string.task_tab_repeating),
}

data class TaskListUiState(
    val tasks: List<Task> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    val filter: TaskFilter = TaskFilter.ALL,
    val kind: TaskKindTab = TaskKindTab.SINGLE,
    /** 生成该状态时的"今天"，界面用它渲染相对日期，不自己再取一次。 */
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
) {
    val isEmpty: Boolean get() = !loading && tasks.isEmpty()

    val isFiltered: Boolean get() = filter != TaskFilter.ALL
}

class TaskListViewModel(container: AppContainer) : ViewModel() {

    private val taskRepository = container.taskRepository
    private val categoryRepository = container.categoryRepository
    private val clock: Clock = container.clock

    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val kind = MutableStateFlow(TaskKindTab.SINGLE)

    val uiState: StateFlow<TaskListUiState> = combine(
        taskRepository.observeAll(),
        categoryRepository.observeAll(),
        filter,
        kind,
        combine(localDates(clock), container.settingsRepository.settings) { date, settings -> date to settings.startOfWeek },
    ) { tasks, categories, currentFilter, currentKind, (today, firstDay) ->
        val zone = clock.zone
        val visible = tasks
            .filter { task -> matchesKind(task, currentKind) }
            .flatMap { task -> filteredInstances(task, currentFilter, today, zone, firstDay) }
            .let { rows -> if (currentFilter == TaskFilter.WEEK) rows.sortedBy { it.anchorDate(zone) } else rows }

        TaskListUiState(
            tasks = visible,
            categories = categories.associateBy { it.id },
            filter = currentFilter,
            kind = currentKind,
            today = today,
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskListUiState(),
    )

    fun setFilter(value: TaskFilter) {
        filter.value = value
    }

    fun setKind(value: TaskKindTab) {
        kind.value = value
    }

    /** 勾选/取消勾选。完成时写入 completedAt，取消时清空。 */
    fun setDone(task: Task, done: Boolean) {
        viewModelScope.launch {
            taskRepository.mark(task, done, clock)
        }
    }

    fun delete(task: Task) {
        viewModelScope.launch { taskRepository.delete(task.id) }
    }
}
