package com.mylife.efficiency.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalStatus
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.ui.screens.goals.GoalHealth
import com.mylife.efficiency.ui.screens.goals.GoalProgress
import com.mylife.efficiency.ui.screens.goals.GoalWindow
import com.mylife.efficiency.ui.screens.goals.goalAchievedValue
import com.mylife.efficiency.ui.screens.goals.goalHealth
import com.mylife.efficiency.ui.screens.goals.goalProgress
import com.mylife.efficiency.ui.screens.goals.goalWindow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate

/** 专注时长的分类汇总，按秒降序。 */
data class FocusShare(val categoryId: Long?, val seconds: Long)

/** 目标进度摘要，供统计页的"目标进度"区块使用。 */
data class StatsGoalRow(
    val goal: Goal,
    val progress: GoalProgress,
    val health: GoalHealth,
    val window: GoalWindow,
)

data class StatsUiState(
    val range: StatsRange = StatsRange.WEEK,
    val anchor: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
    val window: DateRange? = null,
    val taskDone: Int = 0,
    val taskTotal: Int = 0,
    val plannedShares: List<CategoryShare> = emptyList(),
    val plannedMinutes: Int = 0,
    val habitStats: HabitRangeStats = HabitRangeStats(0, 0, 0, 0),
    val focusShares: List<FocusShare> = emptyList(),
    val focusSeconds: Long = 0L,
    val categories: List<Category> = emptyList(),
    val goals: List<StatsGoalRow> = emptyList(),
) {
    /** 没有可用于统计的记录时，页面要诚实说"没有数据"，而不是画 0%。 */
    val hasTaskData: Boolean get() = taskTotal > 0
    val hasHabitData: Boolean get() = habitStats.planned > 0
    val hasPlannedData: Boolean get() = plannedMinutes > 0
    val hasFocusData: Boolean get() = focusSeconds > 0L
    val hasGoals: Boolean get() = goals.isNotEmpty()
}

private data class StatsQuery(val range: StatsRange, val anchor: LocalDate)

/** 一次聚合所需的全部原始输入。 */
private data class StatsBase(
    val tasks: List<Task>,
    val habits: List<Habit>,
    val categories: List<Category>,
    val goals: List<Goal>,
    val startOfWeek: DayOfWeek,
    val records: Map<Long, Map<LocalDate, HabitRecord>> = emptyMap(),
)

/**
 * 统计页：所有数字都从原始记录现算（ADR-029），不缓存、不伪造趋势。
 * 区间切换只改查询参数，聚合逻辑全在 StatsModels 的纯函数里。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(private val container: AppContainer) : ViewModel() {

    private val query = MutableStateFlow(
        StatsQuery(range = StatsRange.WEEK, anchor = LocalDate.now(container.clock)),
    )
    private val tick = MutableStateFlow(0L)

    val uiState: StateFlow<StatsUiState> = combine(query, tick) { key, _ -> key }
        .flatMapLatest { key -> stateFlowFor(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    private fun recordsOf(window: DateRange): Flow<Map<Long, Map<LocalDate, HabitRecord>>> =
        container.habitRecordRepository
            .observeBetween(window.from, window.to)
            .map { records -> records.groupBy { it.habitId }.mapValues { (_, rows) -> rows.associateBy { it.date } } }

    private fun stateFlowFor(key: StatsQuery): Flow<StatsUiState> {
        val sources = combine(
            container.taskRepository.observeAll(),
            container.habitRepository.observeActive(),
            container.categoryRepository.observeAll(),
            container.goalRepository.observeAll(),
            container.settingsRepository.settings,
        ) { tasks, habits, categories, goals, settings ->
            StatsBase(
                tasks = tasks,
                habits = habits,
                categories = categories,
                goals = goals,
                startOfWeek = settings.startOfWeek,
            )
        }
        return sources
            .flatMapLatest { base ->
                val window = statsRange(key.range, key.anchor, base.startOfWeek)
                recordsOf(window).map { records -> base.copy(records = records) }
            }
            .map { base -> buildState(key, base) }
    }

    private suspend fun buildState(key: StatsQuery, base: StatsBase): StatsUiState {
        val today = LocalDate.now(container.clock)
        val window = statsRange(key.range, key.anchor, base.startOfWeek)
        val (from, to) = window.instants(container.clock.zone)
        val completion = container.taskRepository.completionStats(from, to)
        val planned = plannedMinutesByCategory(base.tasks, window, container.clock.zone)
        val habits = habitRangeStats(base.habits, base.records, window, today, container.clock.zone)
        val focusShares = container.focusRepository
            .completedSecondsByCategory(from, to)
            .map { (categoryId, seconds) -> FocusShare(categoryId, seconds) }
            .sortedByDescending { it.seconds }
        val goalRows = base.goals
            .filter { it.status == GoalStatus.ACTIVE ||
                it.status == GoalStatus.PAUSED }
            .map { goal ->
                val goalWin = goalWindow(goal, today, base.startOfWeek)
                val achieved = goalAchievedValue(goal, goalWin, container.clock.zone, container.goalRepository)
                StatsGoalRow(
                    goal = goal,
                    progress = goalProgress(goal, achieved, hasData = true),
                    health = goalHealth(goal, today),
                    window = goalWin,
                )
            }
        return StatsUiState(
            range = key.range,
            anchor = key.anchor,
            today = today,
            loading = false,
            window = window,
            taskDone = completion.done,
            taskTotal = completion.total,
            plannedShares = planned,
            plannedMinutes = planned.sumOf { it.minutes },
            habitStats = habits,
            focusShares = focusShares,
            focusSeconds = focusShares.sumOf { it.seconds },
            categories = base.categories,
            goals = goalRows,
        )
    }

    /** 切换区间：日/周/月按当前锚点原地换算，不把锚点挪到今天。 */
    fun setRange(range: StatsRange) {
        query.value = query.value.copy(range = range)
    }

    fun previous() = shift(-1)

    fun next() = shift(1)

    fun showToday() {
        query.value = query.value.copy(anchor = LocalDate.now(container.clock))
    }

    private fun shift(direction: Int) {
        val current = query.value
        val anchor = when (current.range) {
            StatsRange.DAY -> current.anchor.plusDays(direction.toLong())
            StatsRange.WEEK -> current.anchor.plusWeeks(direction.toLong())
            StatsRange.MONTH -> current.anchor.plusMonths(direction.toLong())
            StatsRange.CUSTOM -> current.anchor.plusDays(7L * direction)
        }
        query.value = current.copy(anchor = anchor)
    }

    /** 回到前台时刷新一次，跨零点的"今天"才会变。 */
    fun refresh() {
        tick.value += 1
    }
}
