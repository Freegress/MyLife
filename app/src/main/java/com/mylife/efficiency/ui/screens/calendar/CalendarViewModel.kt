package com.mylife.efficiency.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.onDate
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * 日历页状态。
 *
 * 只放"算好的结果"：当前视图、锚点日期、要画的块、当周七天、当月网格。
 * 布局细节（重叠分列、色点）不在这里预计算——月视图有 42 个格子，
 * 每格都算一遍布局是浪费，交给 Composable 按需调用 [CalendarModels] 里的纯函数。
 */
data class CalendarUiState(
    val view: CalendarView = CalendarView.WEEK,
    /** 当前视图的锚点：日视图就是那一天，周视图所在周，月视图所在月。 */
    val anchor: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val startOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val blocks: List<CalendarBlock> = emptyList(),
    val loading: Boolean = true,
) {
    val zone: ZoneId get() = ZoneId.systemDefault()

    /** 日视图的那一天。 */
    val day: LocalDate get() = anchor

    /** 周视图的七天。 */
    val weekDays: List<LocalDate> get() = weekDaysOf(anchor, startOfWeek)

    val month: YearMonth get() = YearMonth.from(anchor)

    /** 月网格（含上/下月补空）。 */
    val monthCells: List<LocalDate?> get() = monthGridOf(month, startOfWeek)

    /** 一周的表头文案顺序跟随 startOfWeek，而不是写死周一到周日。 */
    val weekHeader: List<DayOfWeek> get() = weekDays.map { it.dayOfWeek }
}

/**
 * 日历页的 ViewModel。
 *
 * 一次性观察全部日程与全部"已排期"任务，在内存里按视图范围过滤/展开重复规则：
 * 个人级数据量下这比"每次翻页都重新查窗口"更简单，也不会因为跨月边界漏掉跨天日程。
 */
class CalendarViewModel(container: AppContainer) : ViewModel() {

    private val scheduleRepository = container.scheduleRepository
    private val taskRepository = container.taskRepository
    private val settingsRepository = container.settingsRepository
    private val calendarFocus = container.calendarFocus
    private val clock: Clock = container.clock

    /** 用户在本页手动切过的视图；null 表示"按偏好里的默认视图"。 */
    private val viewOverride = MutableStateFlow<CalendarView?>(null)

    /** 用户主动定位到的日期；null 表示"今天"。 */
    private val anchorOverride = MutableStateFlow<LocalDate?>(null)

    private val tick = MutableStateFlow(0)

    init {
        // 从任务编辑器跳过来时，一次性把视图切到那一天。
        viewModelScope.launch {
            calendarFocus.pending.collect { instant ->
                if (instant == null) return@collect
                anchorOverride.value = instant.atZone(clock.zone).toLocalDate()
                viewOverride.value = CalendarView.DAY
                calendarFocus.consume()
            }
        }
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        combine(
            scheduleRepository.observeAll(),
            taskRepository.observePlanned(),
        ) { entries, tasks -> toBlocks(entries, tasks) },
        settingsRepository.settings,
        viewOverride,
        anchorOverride,
        tick,
    ) { blocks, settings, override, anchor, _ ->
        buildState(blocks, settings, override, anchor)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    private fun toBlocks(entries: List<ScheduleEntry>, tasks: List<Task>): List<CalendarBlock> {
        val fromEvents = entries.map { scheduleBlock(it) }
        val fromTasks = tasks.flatMap { task ->
            if (task.plannedStartAt != null) {
                listOfNotNull(taskBlock(task))
            } else {
                // 没有固定时刻的重复计划，只在用户拖动安排过的那一天画时间块。
                task.occurrences.keys.mapNotNull { day ->
                    val instance = task.onDate(day, clock.zone) ?: return@mapNotNull null
                    taskBlock(instance)?.copy(key = "task-${task.id}-$day", repeat = Repeat.none)
                }
            }
        }
        return fromEvents + fromTasks
    }

    private fun buildState(
        blocks: List<CalendarBlock>,
        settings: AppSettings,
        override: CalendarView?,
        anchor: LocalDate?,
    ): CalendarUiState {
        val today = LocalDate.now(clock)
        return CalendarUiState(
            view = override ?: CalendarView.fromKey(settings.defaultCalendarView),
            anchor = anchor ?: today,
            today = today,
            startOfWeek = settings.startOfWeek,
            blocks = blocks,
            loading = false,
        )
    }

    fun setView(view: CalendarView) {
        viewOverride.value = view
    }

    /** 上/下一页：日视图 ±1 天、周视图 ±7 天、月视图 ±1 月。 */
    fun previous() = shift(-1)

    fun next() = shift(1)

    private fun shift(direction: Int) {
        val state = uiState.value
        anchorOverride.value = when (state.view) {
            CalendarView.DAY -> state.anchor.plusDays(direction.toLong())
            CalendarView.WEEK -> state.anchor.plusWeeks(direction.toLong())
            CalendarView.MONTH -> state.anchor.plusMonths(direction.toLong())
        }
    }

    fun showToday() {
        anchorOverride.value = LocalDate.now(clock)
    }

    /**
     * 周视图里点日期胶囊：只换锚点，留在周列表。
     *
     * 周视图是"一整周摊开"的形态，点一天就跳到日视图会让人失去上下文；
     * 页面自己靠 [CalendarUiState.anchor] 把对应分组滚到眼前即可。
     */
    fun selectDay(date: LocalDate) {
        anchorOverride.value = date
    }

    /** 从月视图点某一天：切到日视图并落在那天。 */
    fun openDay(date: LocalDate) {
        anchorOverride.value = date
        viewOverride.value = CalendarView.DAY
    }

    /** 跨零点、修改过默认视图后回到前台用。 */
    fun refresh() {
        tick.value = tick.value + 1
    }
}
