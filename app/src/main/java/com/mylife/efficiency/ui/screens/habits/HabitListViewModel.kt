package com.mylife.efficiency.ui.screens.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

/** 列表一行需要的全部东西：习惯本体 + 横滑区里每一天的格子（末格是今天）。 */
data class HabitRowState(
    val habit: Habit,
    /** 升序 [HABIT_STRIP_DAYS] 天，下标 [todayIndex] 是今天。 */
    val days: List<HabitDayCell>,
    val todayIndex: Int,
) {
    /** 今日列表和顶部完成数都读取这一格。 */
    val todayCell: HabitDayCell get() = days[todayIndex]
}

data class HabitListUiState(
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
    /** 横滑区的列，所有行共用同一份，表头和格子才不会错位。 */
    val dates: List<LocalDate> = emptyList(),
    val rows: List<HabitRowState> = emptyList(),
) {
    val hasHabits: Boolean get() = rows.isNotEmpty()
}

/**
 * 习惯列表：每个习惯最近 [HABIT_STRIP_DAYS] 天的记录。
 *
 * 记录一次性按窗口读进来，不为每个习惯各开一个流（否则 10 个习惯就是 10 个子查询
 * 加 10 次重组）。打卡接口全部带 date：横滑看过历史之后可以直接补记，
 * 不用绕到详情页去。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HabitListViewModel(container: AppContainer) : ViewModel() {

    private val habitRepository = container.habitRepository
    private val habitRecordRepository = container.habitRecordRepository
    private val clock: Clock = container.clock

    private val tick = MutableStateFlow(0)

    private val records = tick.flatMapLatest {
        val today = LocalDate.now(clock)
        habitRecordRepository.observeBetween(today.minusDays(HABIT_STRIP_DAYS - 1L), today)
    }

    val uiState: StateFlow<HabitListUiState> = combine(
        habitRepository.observeActive(),
        records,
        tick,
    ) { habits, allRecords, _ ->
        buildState(habits, allRecords)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitListUiState(),
    )

    private fun buildState(
        habits: List<Habit>,
        allRecords: List<HabitRecord>,
    ): HabitListUiState {
        val today = LocalDate.now(clock)
        val byHabit = allRecords.groupBy { it.habitId }

        val rows = habits.map { habit ->
            val byDate = byHabit[habit.id].orEmpty().associateBy { it.date }
            val days = habit.stripCells(byDate, today, zone = clock.zone)
            HabitRowState(
                habit = habit,
                days = days,
                todayIndex = days.todayIndex(),
            )
        }

        return HabitListUiState(
            today = today,
            loading = false,
            dates = habitStripDates(today),
            rows = rows,
        )
    }
    internal val recorder = HabitRecorder(habitRecordRepository, clock, viewModelScope)

    fun refresh() {
        tick.value = tick.value + 1
    }
}
