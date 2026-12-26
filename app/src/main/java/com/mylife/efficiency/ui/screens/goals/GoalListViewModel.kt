package com.mylife.efficiency.ui.screens.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/** 一条目标的展示态：进度、健康度、当前窗口都算好，列表只管画。 */
data class GoalRowState(
    val goal: Goal,
    val progress: GoalProgress,
    val health: GoalHealth,
    val window: GoalWindow,
)

data class GoalListUiState(
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
    val running: List<GoalRowState> = emptyList(),
    val finished: List<GoalRowState> = emptyList(),
) {
    val hasGoals: Boolean get() = running.isNotEmpty() || finished.isNotEmpty()
    val runningCount: Int get() = running.size
    val finishedCount: Int get() = finished.size
}

/**
 * 目标列表：进行中（ACTIVE / PAUSED）与已结束（COMPLETED / ARCHIVED）分两组。
 * 进度每次都实时算，不落库（见 ADR-029）。
 */
class GoalListViewModel(private val container: AppContainer) : ViewModel() {

    private val tick = MutableStateFlow(0L)

    val uiState: StateFlow<GoalListUiState> = combine(
        container.goalRepository.observeAll(),
        container.settingsRepository.settings,
        tick,
    ) { goals, settings, _ -> goals to settings }
        .map { (goals, settings) ->
            val today = LocalDate.now(container.clock)
            val rows = goals.map { goal -> rowOf(goal, today, settings.startOfWeek) }
            GoalListUiState(
                today = today,
                loading = false,
                running = rows.filter { it.goal.status == GoalStatus.ACTIVE || it.goal.status == GoalStatus.PAUSED },
                finished = rows.filter { it.goal.status == GoalStatus.COMPLETED || it.goal.status == GoalStatus.ARCHIVED },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalListUiState())

    private suspend fun rowOf(goal: Goal, today: LocalDate, startOfWeek: DayOfWeek): GoalRowState {
        val window = goalWindow(goal, today, startOfWeek)
        val achieved = goalAchievedValue(goal, window, container.clock.zone, container.goalRepository)
        return GoalRowState(
            goal = goal,
            progress = goalProgress(goal, achieved, hasData = true),
            health = goalHealth(goal, today),
            window = window,
        )
    }

    fun setStatus(goal: Goal, status: GoalStatus) {
        viewModelScope.launch { container.goalRepository.update(goal.copy(status = status)) }
    }

    fun delete(goal: Goal) {
        viewModelScope.launch { container.goalRepository.delete(goal.id) }
    }

    fun refresh() {
        tick.value += 1
    }
}