package com.mylife.efficiency.ui.screens.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalHabitLink
import com.mylife.efficiency.domain.model.GoalStatus
import com.mylife.efficiency.domain.model.GoalTaskLink
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.Task
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GoalDetailUiState(
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val deleted: Boolean = false,
    val goal: Goal? = null,
    val window: GoalWindow? = null,
    val progress: GoalProgress? = null,
    val health: GoalHealth = GoalHealth.ON_TRACK,
    val linkedTasks: List<Task> = emptyList(),
    val linkedHabits: List<Habit> = emptyList(),
    val availableTasks: List<Task> = emptyList(),
    val availableHabits: List<Habit> = emptyList(),
    val categories: List<Category> = emptyList(),
) {
    val needsManualValue: Boolean get() = goal?.source == GoalProgressSource.MANUAL_VALUE
    val hasLinks: Boolean get() = linkedTasks.isNotEmpty() || linkedHabits.isNotEmpty()
}

/** 详情页的数据源快照，减少 combine 的参数嵌套。 */
private data class GoalDetailSnapshot(
    val goal: Goal?,
    val taskIds: List<Long>,
    val habitIds: List<Long>,
    val tasks: List<Task>,
    val habits: List<Habit>,
)

/**
 * 目标详情：进度、口径说明、关联的任务/习惯。
 * 关联变化会立刻重算进度（countCompletedTasks 依赖 link 表）。
 */
class GoalDetailViewModel(
    private val container: AppContainer,
    private val goalId: Long,
) : ViewModel() {

    private val tick = MutableStateFlow(0L)
    private val deleted = MutableStateFlow(false)
    private var latest: Goal? = null

    private val snapshot = combine(
        container.goalRepository.observeAll(),
        container.goalRepository.observeTaskIds(goalId),
        container.goalRepository.observeHabitIds(goalId),
        container.taskRepository.observeAll(),
        container.habitRepository.observeAll(),
    ) { goals, taskIds, habitIds, tasks, habits ->
        GoalDetailSnapshot(
            goal = goals.firstOrNull { it.id == goalId },
            taskIds = taskIds,
            habitIds = habitIds,
            tasks = tasks,
            habits = habits,
        )
    }

    private val withCategories = snapshot.combine(container.categoryRepository.observeAll()) { snap, categories ->
        snap to categories
    }

    private val withSettings = withCategories.combine(container.settingsRepository.settings) { pair, settings ->
        Triple(pair.first, pair.second, settings)
    }

    val uiState: StateFlow<GoalDetailUiState> = combine(withSettings, tick, deleted) { triple, _, isDeleted ->
        val (snap, categories, settings) = triple
        buildState(snap, categories, settings, isDeleted)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalDetailUiState())

    private suspend fun buildState(
        snap: GoalDetailSnapshot,
        categories: List<Category>,
        settings: AppSettings,
        isDeleted: Boolean,
    ): GoalDetailUiState {
        val goal = snap.goal
        latest = goal
        if (goal == null) {
            return GoalDetailUiState(
                loading = false,
                notFound = !isDeleted,
                deleted = isDeleted,
                categories = categories,
            )
        }
        val today = LocalDate.now(container.clock)
        val window = goalWindow(goal, today, settings.startOfWeek)
        val achieved = goalAchievedValue(goal, window, container.clock.zone, container.goalRepository)
        val tasksById = snap.tasks.associateBy { it.id }
        val habitsById = snap.habits.associateBy { it.id }
        return GoalDetailUiState(
            today = today,
            loading = false,
            goal = goal,
            window = window,
            progress = goalProgress(goal, achieved, hasData = true),
            health = goalHealth(goal, today),
            linkedTasks = snap.taskIds.mapNotNull { tasksById[it] },
            linkedHabits = snap.habitIds.mapNotNull { habitsById[it] },
            availableTasks = snap.tasks.filter { it.id !in snap.taskIds },
            availableHabits = snap.habits.filter { it.id !in snap.habitIds },
            categories = categories,
        )
    }

    fun linkTasks(taskIds: List<Long>) {
        val goal = latest ?: return
        if (taskIds.isEmpty()) return
        viewModelScope.launch { container.goalRepository.linkTasks(taskIds.map { GoalTaskLink(goal.id, it) }) }
    }

    fun unlinkTask(taskId: Long) {
        val goal = latest ?: return
        viewModelScope.launch { container.goalRepository.unlinkTask(goal.id, taskId) }
    }

    fun linkHabits(habitIds: List<Long>) {
        val goal = latest ?: return
        if (habitIds.isEmpty()) return
        viewModelScope.launch { container.goalRepository.linkHabits(habitIds.map { GoalHabitLink(goal.id, it) }) }
    }

    fun unlinkHabit(habitId: Long) {
        val goal = latest ?: return
        viewModelScope.launch { container.goalRepository.unlinkHabit(goal.id, habitId) }
    }

    /** 手动口径：把"当前值"整体改掉，不累加，避免误点造成漂移。 */
    fun setManualValue(value: Double) {
        val goal = latest ?: return
        if (goal.source != GoalProgressSource.MANUAL_VALUE) return
        viewModelScope.launch {
            container.goalRepository.update(goal.copy(manualValue = value.coerceAtLeast(0.0)))
        }
    }

    fun addManualDelta(delta: Double) {
        val goal = latest ?: return
        if (goal.source != GoalProgressSource.MANUAL_VALUE) return
        viewModelScope.launch {
            val next = (goal.manualValue + delta).coerceAtLeast(0.0)
            container.goalRepository.update(goal.copy(manualValue = next))
        }
    }

    fun setStatus(status: GoalStatus) {
        val goal = latest ?: return
        viewModelScope.launch { container.goalRepository.update(goal.copy(status = status)) }
    }

    fun delete() {
        val goal = latest ?: return
        viewModelScope.launch {
            container.goalRepository.delete(goal.id)
            deleted.value = true
        }
    }

    fun refresh() {
        tick.value += 1
    }
}