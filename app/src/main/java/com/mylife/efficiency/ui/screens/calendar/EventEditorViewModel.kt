package com.mylife.efficiency.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.domain.model.ScheduleEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 日程编辑页状态。
 *
 * 日期与时刻分开存（和任务编辑器一致，ADR-023）：这样"只填日期不填时刻"是合法中间态，
 * 提交时才由 [toInstant] 折成 Instant，日历上也就不会出现半个时间。
 */
data class EventEditorUiState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val isNew: Boolean = true,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val allDay: Boolean = false,
    val startDate: LocalDate = LocalDate.now(),
    val startTime: LocalTime? = null,
    val endDate: LocalDate = LocalDate.now(),
    val endTime: LocalTime? = null,
    val colorArgb: Long? = null,
    val repeatKind: RepeatKind = RepeatKind.NONE,
    val repeatDays: Set<DayOfWeek> = emptySet(),
    /** 从任务跳过来时保留的关联，编辑界面上只读展示。 */
    val taskId: Long? = null,
    /** 提醒相对开始时间提前多少分钟（0 = 准点）。null 表示不提醒。 */
    val reminderOffsetMinutes: Int? = null,
    val titleError: Boolean = false,
    val timeError: Boolean = false,
    val repeatError: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
) {
    /** 全天日程共用一天时显示成"开始日当天"，不需要用户填结束日期。 */
    val singleDayAllDay: Boolean get() = allDay && startDate == endDate
}

/**
 * 日程创建/编辑。
 *
 * @param eventId 0 表示新建。
 * @param initialStartMillis 新建时由日历传入的默认起点（点 FAB 或在时间轴上点空白处）。
 */
class EventEditorViewModel(
    container: AppContainer,
    private val eventId: Long,
    initialStartMillis: Long,
) : ViewModel() {

    private val scheduleRepository = container.scheduleRepository
    private val clock: Clock = container.clock
    private val zone: ZoneId get() = clock.zone

    private val _state = MutableStateFlow(
        if (eventId == 0L) initialState(initialStartMillis) else EventEditorUiState(),
    )
    val state: StateFlow<EventEditorUiState> = _state.asStateFlow()

    private var existing: ScheduleEntry? = null

    init {
        if (eventId != 0L) {
            viewModelScope.launch {
                val entry = scheduleRepository.get(eventId)
                if (entry == null) {
                    _state.update { it.copy(loading = false, notFound = true) }
                    return@launch
                }
                existing = entry
                _state.value = entry.toUiState()
            }
        }
    }

    private fun initialState(startMillis: Long): EventEditorUiState {
        val start = Instant.ofEpochMilli(startMillis).atZone(zone)
        val end = start.plusMinutes(CALENDAR_DEFAULT_EVENT_MINUTES)
        return EventEditorUiState(
            loading = false,
            isNew = true,
            startDate = start.toLocalDate(),
            startTime = start.toLocalTime().withSecond(0).withNano(0),
            endDate = end.toLocalDate(),
            endTime = end.toLocalTime().withSecond(0).withNano(0),
        )
    }

    private fun ScheduleEntry.toUiState(): EventEditorUiState {
        val start = startAt.atZone(zone)
        val end = endAt.atZone(zone)
        return EventEditorUiState(
            loading = false,
            isNew = false,
            title = title,
            description = description,
            location = location,
            allDay = allDay,
            startDate = start.toLocalDate(),
            startTime = if (allDay) null else start.toLocalTime(),
            endDate = end.toLocalDate(),
            endTime = if (allDay) null else end.toLocalTime(),
            colorArgb = colorArgb,
            repeatKind = repeat.kind,
            repeatDays = daysOfMask(repeat.daysMask),
            taskId = taskId,
            reminderOffsetMinutes = reminderAt?.let {
                java.time.Duration.between(it, startAt).toMinutes().toInt().coerceAtLeast(0)
            },
        )
    }

    fun setTitle(value: String) {
        _state.update { it.copy(title = value, titleError = false) }
    }

    fun setDescription(value: String) {
        _state.update { it.copy(description = value) }
    }

    fun setLocation(value: String) {
        _state.update { it.copy(location = value) }
    }

    fun setAllDay(value: Boolean) {
        _state.update { it.copy(allDay = value, timeError = false) }
    }

    /** 改开始日期时，若结束日期比它早，顺手把结束日期一起推过去。 */
    fun setStartDate(date: LocalDate) {
        _state.update {
            it.copy(
                startDate = date,
                endDate = if (it.endDate.isBefore(date)) date else it.endDate,
                timeError = false,
            )
        }
    }

    fun setStartTime(time: LocalTime) {
        _state.update { it.copy(startTime = time, timeError = false) }
    }

    fun setEndDate(date: LocalDate) {
        _state.update { it.copy(endDate = date, timeError = false) }
    }

    fun setEndTime(time: LocalTime) {
        _state.update { it.copy(endTime = time, timeError = false) }
    }

    fun setColor(colorArgb: Long?) {
        _state.update { it.copy(colorArgb = colorArgb) }
    }

    fun setReminderOffset(minutes: Int?) {
        _state.update { it.copy(reminderOffsetMinutes = minutes) }
    }

    fun setRepeatKind(kind: RepeatKind) {
        _state.update {
            when (kind) {
                RepeatKind.NONE -> it.copy(repeatKind = kind, repeatDays = emptySet(), repeatError = false)
                RepeatKind.DAILY -> it.copy(repeatKind = kind, repeatError = false)
                RepeatKind.WEEKLY -> it.copy(
                    repeatKind = kind,
                    repeatDays = it.repeatDays.ifEmpty { setOf(it.startDate.dayOfWeek) },
                    repeatError = false,
                )
            }
        }
    }

    fun toggleRepeatDay(day: DayOfWeek) {
        _state.update {
            val days = if (day in it.repeatDays) it.repeatDays - day else it.repeatDays + day
            it.copy(repeatDays = days, repeatError = false)
        }
    }

    fun save() {
        val snapshot = _state.value
        if (snapshot.title.isBlank()) {
            _state.update { it.copy(titleError = true) }
            return
        }
        if (snapshot.repeatKind == RepeatKind.WEEKLY && snapshot.repeatDays.isEmpty()) {
            _state.update { it.copy(repeatError = true) }
            return
        }
        val start = snapshot.toInstant(isStart = true, zone = zone)
        val end = snapshot.toInstant(isStart = false, zone = zone)
        if (invalidEventRange(start, end, snapshot.allDay, zone)) {
            _state.update { it.copy(timeError = true) }
            return
        }

        val now = clock.instant()
        val repeat = when (snapshot.repeatKind) {
            RepeatKind.NONE -> Repeat.none
            RepeatKind.DAILY -> Repeat.daily()
            RepeatKind.WEEKLY -> Repeat.weeklyMask(maskOfDays(snapshot.repeatDays))
        }
        val base = existing
        val entry = ScheduleEntry(
            id = base?.id ?: 0L,
            title = snapshot.title.trim(),
            description = snapshot.description.trim(),
            startAt = start,
            endAt = end,
            allDay = snapshot.allDay,
            location = snapshot.location.trim(),
            colorArgb = snapshot.colorArgb,
            repeat = repeat,
            taskId = base?.taskId ?: snapshot.taskId,
            categoryId = base?.categoryId,
            createdAt = base?.createdAt ?: now,
            reminderAt = snapshot.reminderOffsetMinutes
                ?.let { start.minusSeconds(it.toLong() * 60L) },
        )

        viewModelScope.launch {
            if (base == null) {
                scheduleRepository.create(entry)
            } else {
                scheduleRepository.update(entry)
            }
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        val id = existing?.id ?: return
        viewModelScope.launch {
            scheduleRepository.delete(id)
            _state.update { it.copy(deleted = true) }
        }
    }

    /**
     * 折成 Instant 的唯一入口。
     *
     * - 全天：开始日 00:00 → 结束日 23:59（当天填一天就是当天整天）。
     * - 普通：日期 + 时刻；时刻没填时，开始按 09:00、结束按 10:00 兜底，
     *   这样"只改日期不改时刻"的用户仍能得到一个合法区间。
     */
    private fun EventEditorUiState.toInstant(isStart: Boolean, zone: ZoneId): Instant {
        if (allDay) {
            return if (isStart) allDayStartOf(startDate, zone) else allDayEndOf(endDate, zone)
        }
        val date = if (isStart) startDate else endDate
        val time = if (isStart) {
            startTime ?: LocalTime.of(9, 0)
        } else {
            endTime ?: startTime?.plusHours(1) ?: LocalTime.of(10, 0)
        }
        return LocalDateTime.of(date, time).atZone(zone).toInstant()
    }
}

/** 7 位二进制：周一的位在最低位，与 [Repeat.daysMask] 的口径一致。 */
internal fun maskOfDays(days: Set<DayOfWeek>): Int =
    days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

internal fun daysOfMask(mask: Int): Set<DayOfWeek> =
    DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()