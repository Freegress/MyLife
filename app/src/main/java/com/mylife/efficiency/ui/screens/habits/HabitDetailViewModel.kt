package com.mylife.efficiency.ui.screens.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.HabitStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class HabitDetailUiState(
    val habit: Habit? = null,
    val today: LocalDate = LocalDate.now(),
    /** 日历正在看的月份。 */
    val month: YearMonth = YearMonth.now(),
    val records: Map<LocalDate, HabitRecord> = emptyMap(),
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val monthAchieved: Int = 0,
    val monthPlanned: Int = 0,
    val weekAchieved: Int = 0,
    val weekPlanned: Int = 0,
    val totalAchieved: Int = 0,
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val habitDeleted: Boolean = false,
) {
    val monthRate: Float get() = if (monthPlanned <= 0) 0f else monthAchieved.toFloat() / monthPlanned
    val weekRate: Float get() = if (weekPlanned <= 0) 0f else weekAchieved.toFloat() / weekPlanned
}

/**
 * 习惯详情：连续天数、完成率、月度热力图、单日补记。
 *
 * 所有统计都从同一份记录 Map 现算，补一条记录三个数字一起变，
 * 不会出现"补记完连续还是旧值"。
 */
class HabitDetailViewModel(
    container: AppContainer,
    private val habitId: Long,
) : ViewModel() {

    private val habitRepository = container.habitRepository
    private val habitRecordRepository = container.habitRecordRepository
    private val clock: Clock = container.clock

    private val habitFlow = MutableStateFlow<Habit?>(null)
    private val monthFlow = MutableStateFlow(YearMonth.now(clock))
    private val tick = MutableStateFlow(0)

    val uiState: StateFlow<HabitDetailUiState> = combine(
        habitFlow,
        habitRecordRepository.observeByHabit(habitId),
        monthFlow,
        tick,
    ) { habit, records, month, _ ->
        buildState(habit, records, month)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitDetailUiState(month = YearMonth.now(clock)),
    )

    init {
        reload()
    }

    private fun buildState(
        habit: Habit?,
        records: List<HabitRecord>,
        month: YearMonth,
    ): HabitDetailUiState {
        val today = LocalDate.now(clock)
        if (habit == null) {
            return HabitDetailUiState(
                month = month,
                today = today,
                loading = false,
                notFound = true,
            )
        }
        val byDate = records.associateBy { it.date }
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        val monthStats = habit.completionBetween(byDate, monthStart, monthEnd, today, clock.zone)
        val weekStart = today.minusDays(6)
        val weekStats = habit.completionBetween(byDate, weekStart, today, today, clock.zone)
        val allStats = habit.completionBetween(
            byDate,
            monthStart.minusMonths(HABIT_HISTORY_MONTHS.toLong()),
            today,
            today,
            clock.zone,
        )
        return HabitDetailUiState(
            habit = habit,
            today = today,
            month = month,
            records = byDate,
            currentStreak = habit.currentStreak(byDate, today, zone = clock.zone),
            bestStreak = habit.bestStreak(byDate, today, clock.zone),
            monthAchieved = monthStats.achieved,
            monthPlanned = monthStats.planned,
            weekAchieved = weekStats.achieved,
            weekPlanned = weekStats.planned,
            totalAchieved = allStats.achieved,
            loading = false,
        )
    }

    fun reload() {
        if (habitId == 0L) return
        viewModelScope.launch {
            val habit = habitRepository.get(habitId)
            habitFlow.value = habit
        }
    }

    fun showMonth(month: YearMonth) {
        monthFlow.value = month
    }

    fun showPreviousMonth() {
        monthFlow.value = monthFlow.value.minusMonths(1)
    }

    fun showNextMonth() {
        monthFlow.value = monthFlow.value.plusMonths(1)
    }

    /** 完成型：勾上 = 达标；再点一次 = 清除记录（删除可撤销的意义在这里体现）。 */
    fun toggleDay(date: LocalDate) {
        val habit = habitFlow.value ?: return
        if (!habit.isScheduledOn(date, clock.zone) || date.isAfter(LocalDate.now(clock))) return
        viewModelScope.launch {
            val existing = habitRecordRepository.get(habit.id, date)
            if (existing != null && habit.isAchieved(existing)) {
                habitRecordRepository.delete(habit.id, date)
            } else {
                write(habit, date, habit.targetValue.coerceAtLeast(1.0), HabitStatus.DONE)
            }
        }
    }

    /** 数值型补记：按实际值与目标值决定状态。 */
    fun recordValue(date: LocalDate, value: Double) {
        val habit = habitFlow.value ?: return
        if (!habit.isScheduledOn(date, clock.zone) || date.isAfter(LocalDate.now(clock)) || value < 0.0) return
        viewModelScope.launch {
            val achieved = habit.recordType == HabitRecordType.CHECK || (habit.targetValue > 0.0 && value >= habit.targetValue)
            write(habit, date, value, if (achieved) HabitStatus.DONE else HabitStatus.MISSED)
        }
    }

    fun skipDay(date: LocalDate) {
        val habit = habitFlow.value ?: return
        if (!habit.isScheduledOn(date, clock.zone) || date.isAfter(LocalDate.now(clock))) return
        viewModelScope.launch { write(habit, date, 0.0, HabitStatus.SKIPPED) }
    }

    fun clearDay(date: LocalDate) {
        viewModelScope.launch { habitRecordRepository.delete(habitId, date) }
    }

    fun deleteHabit() {
        viewModelScope.launch {
            habitRepository.delete(habitId)
            habitFlow.value = null
        }
    }

    fun setArchived(archived: Boolean) {
        viewModelScope.launch {
            habitRepository.setArchived(habitId, archived)
            habitFlow.value = habitRepository.get(habitId)
        }
    }

    private suspend fun write(habit: Habit, date: LocalDate, value: Double, status: HabitStatus) {
        val now = clock.instant()
        habitRecordRepository.upsert(
            HabitRecord(
                id = 0L,
                habitId = habit.id,
                date = date,
                value = value,
                status = status,
                note = "",
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
}

/** 详情页统计回看的历史窗口（月）。 */
internal const val HABIT_HISTORY_MONTHS = 12
