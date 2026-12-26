package com.mylife.efficiency.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.util.localDates
import com.mylife.efficiency.domain.repository.mark
import java.time.LocalDate
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal data class AnniversaryList(
    val today: LocalDate,
    val items: List<Anniversary> = emptyList(),
) {
    val remaining: Long? get() = items.firstOrNull()?.daysFrom(today)?.takeIf { it >= 0 }
}

internal fun pendingByPriority(tasks: List<Task>) = tasks.filterNot { it.isCompleted }.groupBy { it.priority }

internal class PlannerViewModel(container: AppContainer) : ViewModel() {
    private val clock = container.clock
    private val tasks = container.taskRepository
    private val anniversaries = container.anniversaries

    val quadrants = combine(tasks.observeAll(), localDates(clock)) { rows, day ->
        pendingByPriority(rows.mapNotNull { it.currentOccurrence(day, clock.zone) })
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())

    val dates = combine(localDates(clock), anniversaries.entries) { today, items ->
        AnniversaryList(today, items.byProximity(today))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), AnniversaryList(LocalDate.now(clock)))

    fun complete(task: Task) {
        viewModelScope.launch { tasks.mark(task, true, clock) }
    }

    fun move(task: Task, priority: Priority) {
        if (task.priority != priority) viewModelScope.launch {
            tasks.updatePriority(task.id, priority, clock.instant())
        }
    }

    suspend fun save(item: Anniversary) = anniversaries.save(item)
    suspend fun delete(id: String) = anniversaries.delete(id)
}
