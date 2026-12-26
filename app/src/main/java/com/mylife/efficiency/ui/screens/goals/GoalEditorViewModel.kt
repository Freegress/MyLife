package com.mylife.efficiency.ui.screens.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

data class GoalEditorUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val title: String = "",
    val description: String = "",
    val source: GoalProgressSource = GoalProgressSource.TASK_COUNT,
    val targetInput: String = "",
    val unit: String = "",
    val period: GoalPeriod = GoalPeriod.WEEK,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val manualInput: String = "",
    val categoryId: Long? = null,
    val categories: List<Category> = emptyList(),
    val titleError: Boolean = false,
    val targetError: Boolean = false,
    val rangeError: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val notFound: Boolean = false,
) {
    /** 只有手动口径才需要人填"当前值"。 */
    val needsManualValue: Boolean get() = source == GoalProgressSource.MANUAL_VALUE

    /** 只有自定义周期才需要选起止日期。 */
    val needsRange: Boolean get() = period == GoalPeriod.CUSTOM
}

/**
 * 目标编辑器。目标本身不存进度，只存"要多少 + 口径 + 周期"，
 * 目标是编辑还是新建由 goalId 决定（0 = 新建）。
 */
class GoalEditorViewModel(
    private val container: AppContainer,
    private val goalId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(
        GoalEditorUiState(
            isNew = goalId == 0L,
            startDate = LocalDate.now(container.clock),
        ),
    )
    val state: StateFlow<GoalEditorUiState> = _state.asStateFlow()

    private var loaded: Goal? = null

    init {
        viewModelScope.launch {
            container.categoryRepository.observeAll().collect { categories ->
                _state.update { it.copy(categories = categories) }
            }
        }
        if (goalId != 0L) {
            viewModelScope.launch {
                val goal = container.goalRepository.get(goalId)
                if (goal == null) {
                    _state.update { it.copy(loading = false, notFound = true) }
                } else {
                    loaded = goal
                    _state.update { current ->
                        current.copy(
                            loading = false,
                            isNew = false,
                            title = goal.name,
                            description = goal.description,
                            source = goal.source,
                            targetInput = formatGoalValue(goal.targetValue),
                            unit = goal.unit,
                            period = goal.period,
                            startDate = goal.startDate,
                            endDate = goal.endDate,
                            manualInput = formatGoalValue(goal.manualValue),
                            categoryId = goal.categoryId,
                        )
                    }
                }
            }
        } else {
            _state.update { it.copy(loading = false) }
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value, titleError = false) }

    fun setDescription(value: String) = _state.update { it.copy(description = value) }

    fun setSource(value: GoalProgressSource) = _state.update { it.copy(source = value) }

    fun setTargetInput(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' }.take(8)
        _state.update { it.copy(targetInput = cleaned, targetError = false) }
    }

    fun setUnit(value: String) = _state.update { it.copy(unit = value.take(8)) }

    fun setManualInput(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' }.take(8)
        _state.update { it.copy(manualInput = cleaned) }
    }

    fun setPeriod(value: GoalPeriod) {
        _state.update { current ->
            val end = when {
                value == GoalPeriod.CUSTOM -> current.endDate ?: current.startDate.plusDays(6)
                else -> current.endDate
            }
            current.copy(period = value, endDate = end, rangeError = false)
        }
    }

    fun setStartDate(value: LocalDate) {
        _state.update { current ->
            val end = current.endDate
            current.copy(
                startDate = value,
                endDate = if (end != null && end.isBefore(value)) value else end,
                rangeError = false,
            )
        }
    }

    fun setEndDate(value: LocalDate?) {
        _state.update { it.copy(endDate = value, rangeError = false) }
    }

    fun setCategory(categoryId: Long?) = _state.update { it.copy(categoryId = categoryId) }

    fun save() {
        val snapshot = _state.value
        val target = snapshot.targetInput.toDoubleOrNull()
        val manual = snapshot.manualInput.toDoubleOrNull() ?: 0.0
        val end = snapshot.endDate
        val titleError = snapshot.title.trim().isEmpty()
        val targetError = target == null || target <= 0.0
        val rangeError = snapshot.period == GoalPeriod.CUSTOM && (end == null || end.isBefore(snapshot.startDate))
        if (titleError || targetError || rangeError) {
            _state.update {
                it.copy(titleError = titleError, targetError = targetError, rangeError = rangeError)
            }
            return
        }
        val resolvedTarget = target ?: return
        val base = loaded
        val goal = Goal(
            id = base?.id ?: 0L,
            name = snapshot.title.trim(),
            description = snapshot.description.trim(),
            source = snapshot.source,
            targetValue = resolvedTarget,
            unit = snapshot.unit.trim(),
            period = snapshot.period,
            startDate = snapshot.startDate,
            endDate = if (snapshot.period == GoalPeriod.CUSTOM) end else null,
            categoryId = snapshot.categoryId,
            status = base?.status ?: GoalStatus.ACTIVE,
            manualValue = if (snapshot.source == GoalProgressSource.MANUAL_VALUE) manual else 0.0,
            createdAt = base?.createdAt ?: Instant.now(container.clock),
        )
        viewModelScope.launch {
            if (base == null) {
                container.goalRepository.create(goal)
            } else {
                container.goalRepository.update(goal)
            }
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        val base = loaded ?: return
        viewModelScope.launch {
            container.goalRepository.delete(base.id)
            _state.update { it.copy(deleted = true) }
        }
    }
}