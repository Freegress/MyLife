package com.mylife.efficiency.ui.screens.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.domain.repository.CategoryRepository
import com.mylife.efficiency.domain.repository.HabitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalTime

data class HabitEditorUiState(
    val habitId: Long = 0L,
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val name: String = "",
    val description: String = "",
    val recordType: HabitRecordType = HabitRecordType.CHECK,
    /** 目标值用字符串存，才能表达"用户清空了输入框"这种中间态。 */
    val targetInput: String = "",
    val unit: String = "",
    val categoryId: Long? = null,
    val iconKey: String = "",
    val colorArgb: Long = DEFAULT_HABIT_COLOR,
    val repeatKind: RepeatKind = RepeatKind.DAILY,
    val repeatDays: Set<DayOfWeek> = emptySet(),
    /** 每天提醒的时刻（0..1439，即一天中的第几分钟）。null 表示不提醒。 */
    val reminderTime: LocalTime? = null,
    val categories: List<Category> = emptyList(),
    val nameError: String? = null,
    val targetError: String? = null,
    val repeatError: String? = null,
    val saving: Boolean = false,
    val saveError: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val notFound: Boolean = false,
) {
    /** 目标值 + 单位是"次数/时长/数值"型才有的字段。 */
    val needsTarget: Boolean get() = recordType != HabitRecordType.CHECK
}

/**
 * 习惯编辑器。
 *
 * 类型一旦从"完成一次"改成计数型，目标值就必须补——校验放在提交时做，
 * 但错误文案直接显示在对应字段下面，不做弹窗。
 */
class HabitEditorViewModel internal constructor(
    private val habitRepository: HabitRepository,
    private val categoryRepository: CategoryRepository,
    private val clock: Clock,
    private val habitId: Long,
) : ViewModel() {
    constructor(container: AppContainer, habitId: Long) : this(
        container.habitRepository, container.categoryRepository, container.clock, habitId,
    )

    private val _state = MutableStateFlow(
        HabitEditorUiState(habitId = habitId, isNew = habitId == 0L),
    )
    val state: StateFlow<HabitEditorUiState> = _state.asStateFlow()

    init {
        // 分类是活的（别处改名这里要跟着变），一直订阅；习惯只读一次。
        viewModelScope.launch {
            categoryRepository.observeAll().collect { list ->
                _state.update { it.copy(categories = list) }
            }
        }
        viewModelScope.launch {
            val habit = if (habitId == 0L) null else habitRepository.get(habitId)
            _state.update {
                it.copy(
                    loading = false,
                    notFound = habitId != 0L && habit == null,
                    name = habit?.name ?: "",
                    description = habit?.description ?: "",
                    recordType = habit?.recordType ?: HabitRecordType.CHECK,
                    targetInput = habit?.takeIf { h -> h.recordType != HabitRecordType.CHECK }
                        ?.let { h -> h.editableAmount(h.targetValue) } ?: "",
                    unit = habit?.unit ?: "",
                    categoryId = habit?.categoryId,
                    iconKey = habit?.iconKey ?: "",
                    colorArgb = habit?.colorArgb ?: DEFAULT_HABIT_COLOR,
                    repeatKind = habit?.repeat?.kind ?: RepeatKind.DAILY,
                    repeatDays = habit?.repeat?.daysMask?.let(::daysOfMask) ?: emptySet(),
                    reminderTime = habit?.reminderMinutesOfDay?.let { minutes ->
                        LocalTime.of(minutes / 60, minutes % 60)
                    },
                )
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, nameError = null) }

    fun setDescription(value: String) = _state.update { it.copy(description = value) }

    fun setGoal(type: HabitRecordType, target: String, unit: String) = _state.update {
        it.copy(
            recordType = type, targetError = null,
            targetInput = if (type == HabitRecordType.CHECK) "" else target,
            unit = if (type == HabitRecordType.CHECK) "" else unit,
        )
    }

    fun setStyle(categoryId: Long?, icon: String?, color: Long?) = _state.update { draft ->
        val category = draft.categories.firstOrNull { it.id == categoryId }
        draft.copy(
            categoryId = categoryId,
            iconKey = icon ?: category?.iconKey.orEmpty(),
            colorArgb = color ?: category?.colorArgb ?: DEFAULT_HABIT_COLOR,
        )
    }

    fun setReminderTime(time: LocalTime?) = _state.update { it.copy(reminderTime = time) }

    fun setRepeat(kind: RepeatKind, days: Set<DayOfWeek>) = _state.update {
        it.copy(repeatKind = kind, repeatDays = days, repeatError = null)
    }

    fun save() {
        val snapshot = _state.value
        if (snapshot.saving || snapshot.saved || snapshot.loading) return
        val name = snapshot.name.trim()
        val nameError = if (name.isEmpty()) "习惯名称不能为空" else null

        val target = snapshot.targetInput.toDoubleOrNull()
        val targetError = when {
            !snapshot.needsTarget -> null
            target == null || !target.isFinite() || target <= 0.0 -> "目标值要大于 0"
            else -> null
        }

        val repeatError = if (snapshot.repeatKind == RepeatKind.WEEKLY && snapshot.repeatDays.isEmpty()) {
            "每周重复至少要选一天"
        } else {
            null
        }

        if (nameError != null || targetError != null || repeatError != null) {
            _state.update {
                it.copy(nameError = nameError, targetError = targetError, repeatError = repeatError)
            }
            return
        }

        _state.update { it.copy(saving = true, saveError = false) }
        viewModelScope.launch {
            try {
                val repeat = when (snapshot.repeatKind) {
                    RepeatKind.NONE -> Repeat.none
                    RepeatKind.DAILY -> Repeat.daily()
                    RepeatKind.WEEKLY -> Repeat.weekly(*snapshot.repeatDays.toTypedArray())
                }
                val existing = if (snapshot.isNew) null else habitRepository.get(snapshot.habitId)
                if (!snapshot.isNew && existing == null) {
                    _state.update { it.copy(saving = false, notFound = true) }
                    return@launch
                }
                val base = Habit(
                    id = snapshot.habitId,
                    name = name,
                    description = snapshot.description.trim(),
                    recordType = snapshot.recordType,
                    targetValue = if (snapshot.needsTarget) target ?: 1.0 else 1.0,
                    unit = if (snapshot.needsTarget) snapshot.unit.trim() else "",
                    categoryId = snapshot.categoryId,
                    iconKey = snapshot.iconKey,
                    colorArgb = snapshot.colorArgb,
                    repeat = repeat,
                    sortOrder = existing?.sortOrder ?: 0,
                    archived = existing?.archived ?: false,
                    createdAt = existing?.createdAt ?: clock.instant(),
                    reminderMinutesOfDay = snapshot.reminderTime?.let { time -> time.hour * 60 + time.minute },
                )
                if (existing == null) {
                    habitRepository.create(base)
                } else {
                    habitRepository.update(base)
                }
                _state.update { it.copy(saved = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(saving = false, saveError = true) }
            }
        }
    }

    fun delete() {
        val snapshot = _state.value
        if (snapshot.isNew) return
        viewModelScope.launch {
            habitRepository.delete(snapshot.habitId)
            _state.update { it.copy(deleted = true) }
        }
    }

    fun setArchived(archived: Boolean) {
        val snapshot = _state.value
        if (snapshot.isNew) return
        viewModelScope.launch {
            habitRepository.setArchived(snapshot.habitId, archived)
            _state.update { it.copy(saved = true) }
        }
    }
}

internal const val DEFAULT_HABIT_COLOR = 0xFF6FD3B4

/** 位图 -> 星期集合。Repeat 的天位约定见 Repeat.weekly。 */
internal fun daysOfMask(mask: Int): Set<DayOfWeek> =
    DayOfWeek.values().toList().filter { day -> mask and (1 shl (day.value - 1)) != 0 }.toSet()
