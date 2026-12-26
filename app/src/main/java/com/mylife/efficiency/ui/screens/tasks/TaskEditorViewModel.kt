package com.mylife.efficiency.ui.screens.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.repository.CategoryRepository
import com.mylife.efficiency.domain.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 任务编辑表单的状态。
 *
 * 日期与时间分开存：允许"只设截止日期、不设具体时刻"，也允许"只有计划时间、没有截止时间"。
 * 提交时才合成 Instant，避免在输入过程中反复时区换算。
 */
data class TaskEditorUiState(
    val taskId: Long = 0L,
    val isNew: Boolean = true,
    val title: String = "",
    val description: String = "",
    val priority: Priority = Priority.MEDIUM,
    val categoryId: Long? = null,
    val iconKey: String? = null,
    val colorArgb: Long? = null,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val plannedStartDate: LocalDate? = null,
    val plannedStartTime: LocalTime? = null,
    val plannedEndDate: LocalDate? = null,
    val plannedEndTime: LocalTime? = null,
    val estimatedMinutes: String = "",
    /** 提前分钟数相对截止时间计算。只排了时段时相对开始时间，0 为准点。 */
    val reminderOffsetMinutes: Int? = null,
    val repeat: Repeat = Repeat.none,
    val categories: List<Category> = emptyList(),
    val titleError: Boolean = false,
    val timeError: Boolean = false,
    val estimateError: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saveError: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val notFound: Boolean = false,
)

/**
 * 任务创建/编辑。taskId 为 0 表示新建。
 *
 * 校验策略：空标题、结束早于开始、预计时长非正整数都在提交时校验并把错误写回状态，
 * 由表单项就地展示，不弹 Toast——移动端一次弹窗打断比行内红字更烦。
 */
class TaskEditorViewModel internal constructor(
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    private val clock: Clock,
    private val taskId: Long,
    initialPriority: Priority = Priority.MEDIUM,
    initialDate: LocalDate? = null,
) : ViewModel() {
    constructor(
        container: AppContainer, taskId: Long,
        priority: Priority = Priority.MEDIUM, date: LocalDate? = null,
    ) : this(
        container.taskRepository, container.categoryRepository, container.clock, taskId, priority, date,
    )

    private val _state = MutableStateFlow(
        TaskEditorUiState(
            taskId = taskId, isNew = taskId == 0L, priority = initialPriority,
            plannedStartDate = initialDate, plannedStartTime = initialDate?.let { LocalTime.of(9, 0) },
        ),
    )
    val state: StateFlow<TaskEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            categoryRepository.observeAll().collect { categories ->
                _state.update { it.copy(categories = categories) }
            }
        }
        if (taskId == 0L) {
            _state.update { it.copy(loading = false) }
        } else {
            viewModelScope.launch { loadExisting() }
        }
    }

    private suspend fun loadExisting() {
        val task = taskRepository.get(taskId)
        if (task == null) {
            _state.update { it.copy(loading = false, notFound = true) }
            return
        }
        val zone = clock.zone
        val anchor = task.dueAt ?: task.plannedStartAt ?: task.plannedEndAt
        val reminderOffset = if (task.reminderAt != null && anchor != null) {
            java.time.Duration.between(task.reminderAt, anchor).toMinutes().toInt()
                .coerceAtLeast(0)
        } else {
            null
        }
        _state.update {
            it.copy(
                title = task.title,
                description = task.description,
                priority = task.priority,
                categoryId = task.categoryId,
                iconKey = task.iconKey,
                colorArgb = task.colorArgb,
                dueDate = task.dueAt?.atZone(zone)?.toLocalDate(),
                dueTime = task.dueAt?.atZone(zone)?.toLocalTime(),
                plannedStartDate = task.plannedStartAt?.atZone(zone)?.toLocalDate(),
                plannedStartTime = task.plannedStartAt?.atZone(zone)?.toLocalTime(),
                plannedEndDate = task.plannedEndAt?.atZone(zone)?.toLocalDate(),
                plannedEndTime = task.plannedEndAt?.atZone(zone)?.toLocalTime(),
                estimatedMinutes = task.estimatedMinutes?.toString().orEmpty(),
                reminderOffsetMinutes = reminderOffset,
                repeat = task.repeat,
                loading = false,
            )
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value, titleError = false) }

    fun setDescription(value: String) = _state.update { it.copy(description = value) }

    fun setPriority(value: Priority) = _state.update { it.copy(priority = value) }

    fun setStyle(categoryId: Long?, iconKey: String?, colorArgb: Long?) = _state.update {
        it.copy(categoryId = categoryId, iconKey = iconKey, colorArgb = colorArgb)
    }

    private fun TaskEditorUiState.keepValidReminder() =
        if (dueDate == null && plannedStartDate == null && plannedEndDate == null)
            copy(reminderOffsetMinutes = null) else this

    fun setDue(date: LocalDate?, time: LocalTime?) =
        _state.update { it.copy(dueDate = date, dueTime = time).keepValidReminder() }

    fun setPlannedStart(date: LocalDate?, time: LocalTime?) = _state.update {
        it.copy(plannedStartDate = date, plannedStartTime = time, timeError = false).keepValidReminder()
    }

    /**
     * 设置计划开始；若还没设结束，就按预计时长（缺省 30 分钟）自动补一个结束时间。
     * 这样用户只填开始时间也能得到一个合法时段，而不是被迫再点两次。
     */
    fun setPlannedStartAndMaybeEnd(date: LocalDate, time: LocalTime) {
        _state.update {
            it.copy(plannedStartDate = date, plannedStartTime = time, timeError = false)
        }
        val snapshot = _state.value
        if (snapshot.plannedEndDate != null) return
        val minutes = (snapshot.estimatedMinutes.toIntOrNull() ?: 30)
            .coerceIn(5, 24 * 60)
            .toLong()
        val end = date.atTime(time).plusMinutes(minutes)
        _state.update {
            it.copy(plannedEndDate = end.toLocalDate(), plannedEndTime = end.toLocalTime())
        }
    }

    fun setPlannedEnd(date: LocalDate?, time: LocalTime?) = _state.update {
        it.copy(plannedEndDate = date, plannedEndTime = time, timeError = false).keepValidReminder()
    }

    /** 选择提醒提前量；null 表示关掉提醒。 */
    fun setReminderOffset(minutes: Int?) = _state.update {
        it.copy(reminderOffsetMinutes = minutes)
    }

    fun setRepeat(value: Repeat) = _state.update { it.copy(repeat = value) }

    fun setEstimatedMinutes(value: String) = _state.update {
        // 只允许数字，粘贴进来的其他字符直接丢掉。
        it.copy(
            estimatedMinutes = value.filter { ch -> ch.isDigit() }.take(5),
            estimateError = false,
        )
    }

    /** 提交。成功时把 saved 置 true，由界面负责返回。 */
    fun save() {
        val snapshot = _state.value
        if (snapshot.saving || snapshot.saved) return
        val trimmedTitle = snapshot.title.trim()
        val zone: ZoneId = clock.zone

        val start = toInstant(snapshot.plannedStartDate, snapshot.plannedStartTime, zone)
        val end = toInstant(snapshot.plannedEndDate, snapshot.plannedEndTime, zone)
        val due = toInstant(snapshot.dueDate, snapshot.dueTime, zone)
        val anchor = due ?: start ?: end
        val reminderAt = snapshot.reminderOffsetMinutes?.let { anchor?.minusSeconds(it * 60L) }
        val timeError = start != null && end != null && end.isBefore(start)

        val estimateText = snapshot.estimatedMinutes.trim()
        val estimate = estimateText.toIntOrNull()
        val estimateError = estimateText.isNotEmpty() && (estimate == null || estimate <= 0)

        val titleError = trimmedTitle.isEmpty()

        if (titleError || timeError || estimateError) {
            _state.update {
                it.copy(titleError = titleError, timeError = timeError, estimateError = estimateError)
            }
            return
        }

        _state.update { it.copy(saving = true, saveError = false) }
        val now = clock.instant()
        viewModelScope.launch {
            try {
                if (snapshot.isNew) {
                    taskRepository.create(
                        Task(
                            title = trimmedTitle,
                            description = snapshot.description.trim(),
                            priority = snapshot.priority,
                            categoryId = snapshot.categoryId,
                            iconKey = snapshot.iconKey,
                            colorArgb = snapshot.colorArgb,
                            createdAt = now,
                            updatedAt = now,
                            dueAt = due,
                            plannedStartAt = start,
                            plannedEndAt = end,
                            estimatedMinutes = estimate,
                            reminderAt = reminderAt,
                            repeat = snapshot.repeat,
                        ),
                    )
                } else {
                    val existing = taskRepository.get(taskId)
                    if (existing == null) {
                        _state.update { it.copy(notFound = true) }
                        return@launch
                    }
                    taskRepository.update(
                        existing.copy(
                            title = trimmedTitle,
                            description = snapshot.description.trim(),
                            priority = snapshot.priority,
                            categoryId = snapshot.categoryId,
                            iconKey = snapshot.iconKey,
                            colorArgb = snapshot.colorArgb,
                            updatedAt = now,
                            dueAt = due,
                            plannedStartAt = start,
                            plannedEndAt = end,
                            estimatedMinutes = estimate,
                            reminderAt = reminderAt,
                            repeat = snapshot.repeat,
                        ),
                    )
                }
                _state.update { it.copy(saved = true) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(saving = false, saveError = true) }
            }
        }
    }

    /**
     * 计算"在日历中查看"要跳到的时刻。
     *
     * 用与 [save] 完全相同的 [toInstant] 口径，所以这里看到的时刻就是存下去的时刻；
     * 还没填开始时间时返回 null，界面据此把入口按钮置灰。
     */
    fun plannedStartInstant(): Instant? {
        val snapshot = _state.value
        return toInstant(snapshot.plannedStartDate, snapshot.plannedStartTime, clock.zone)
    }

    fun delete() {
        if (_state.value.isNew) return
        viewModelScope.launch {
            taskRepository.delete(taskId)
            _state.update { it.copy(deleted = true) }
        }
    }

    /** 只给了日期没给时刻时，截止时间按当天 23:59 处理，而不是 00:00（否则一创建就逾期）。 */
    private fun toInstant(date: LocalDate?, time: LocalTime?, zone: ZoneId): Instant? {
        if (date == null) return null
        val effective = time ?: LocalTime.of(23, 59)
        return date.atTime(effective).atZone(zone).toInstant()
    }

}
