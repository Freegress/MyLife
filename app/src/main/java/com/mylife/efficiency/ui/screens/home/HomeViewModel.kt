package com.mylife.efficiency.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Anniversary
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.anchorDate
import com.mylife.efficiency.domain.repository.mark
import com.mylife.efficiency.ui.screens.habits.HabitRecorder
import com.mylife.efficiency.ui.util.localDates
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal data class HomeUiState(
    val today: LocalDate,
    val selected: LocalDate = today,
    val firstDay: DayOfWeek = DayOfWeek.MONDAY,
    val entries: Map<LocalDate, List<HomeDayEntry>> = emptyMap(),
    val allEntries: Map<LocalDate, List<HomeDayEntry>> = entries,
    val anniversaries: Map<LocalDate, List<Anniversary>> = emptyMap(),
    val categories: Map<Long, Category> = emptyMap(),
    val zone: ZoneId = ZoneId.systemDefault(),
)

class HomeViewModel(container: AppContainer) : ViewModel() {
    internal val clock = container.clock
    private val taskRepository = container.taskRepository
    private val habitRecordRepository = container.habitRecordRepository
    private val selection = MutableStateFlow<LocalDate?>(null)

    private data class Window(val today: LocalDate, val selected: LocalDate, val firstDay: DayOfWeek)

    private val window = combine(
        localDates(clock), selection,
        container.settingsRepository.settings.map { it.startOfWeek }.distinctUntilChanged(),
    ) { today, date, first -> Window(today, date ?: today, first) }

    // 月历打点和时间轴使用同一份数据。月首月尾查询到整周，包含相邻月份。
    internal val uiState = combine(
        taskRepository.observeAll(),
        container.categoryRepository.observeAll(),
        container.habitRepository.observeActive(),
        container.scheduleRepository.observeAll(),
        combine(window, habitRecordRepository.observeBetween(LocalDate.MIN, LocalDate.MAX)) { range, records ->
            range to records
        },
    ) { tasks, categories, habits, events, (range, records) ->
        val days = homeDateRange(range.selected, range.firstDay)
        val recordsByDate = records.groupBy { it.date }
        val (repeating, singles) = tasks.partition { it.repeat.isRepeating }
        val tasksByDate = singles.groupBy { it.anchorDate(clock.zone) }
        HomeUiState(
            today = range.today, selected = range.selected, firstDay = range.firstDay,
            allEntries = allAgendaEntries(tasks, habits, records, events, range.today, clock.zone),
            entries = days.associateWith { date ->
                homeDayEntries(date, tasksByDate[date].orEmpty() + repeating, habits, recordsByDate[date].orEmpty(),
                    events, range.today, clock.zone)
            },
            categories = categories.associateBy { it.id },
            zone = clock.zone,
        )
    }.combine(container.anniversaries.entries) { agenda, dates ->
        agenda.copy(anniversaries = dates.groupBy { it.date })
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(), HomeUiState(LocalDate.now(clock), zone = clock.zone),
    )

    fun selectDate(date: LocalDate?) {
        selection.value = date?.takeUnless { it == LocalDate.now(clock) }
    }

    fun setDone(task: Task, done: Boolean) {
        viewModelScope.launch {
            taskRepository.mark(task, done, clock)
        }
    }

    fun move(task: Task, start: Instant) {
        viewModelScope.launch { taskRepository.move(task, start, clock.instant()) }
    }

    internal val recorder = HabitRecorder(habitRecordRepository, clock, viewModelScope)
}

internal fun greetingFor(hour: Int): String = when (hour) {
    in 5..10 -> "早上好"
    in 11..13 -> "中午好"
    in 14..18 -> "下午好"
    in 19..23 -> "晚上好"
    else -> "夜深了"
}
