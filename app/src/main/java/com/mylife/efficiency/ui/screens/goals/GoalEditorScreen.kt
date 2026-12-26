package com.mylife.efficiency.ui.screens.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AppDatePickerDialog
import com.mylife.efficiency.ui.components.CategoryAvatar
import com.mylife.efficiency.ui.components.ConfirmDialog
import com.mylife.efficiency.ui.components.AppInfoHint
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.PrimaryButton
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.DateTimeFormat
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 目标编辑器。目标的"怎么算"决定字段：手动口径才出现当前值，自定义周期才出现结束日期。
 * 所有校验都在提交时统一做一次，错误就地显示在字段下面。
 */
@Composable
fun GoalEditorScreen(
    goalId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GoalEditorViewModel = viewModel(
        factory = remember(goalId) { AppViewModelFactory.goalEditor(goalId) },
        key = "goal-editor-" + goalId.toString(),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var picker by remember { mutableStateOf<GoalDateField?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }

    val createdRes = R.string.goal_toast_created
    val savedRes = R.string.goal_toast_saved
    val deletedRes = R.string.goal_toast_deleted

    LaunchedEffect(state.saved, state.deleted) {
        when {
            state.deleted -> {
                snackbarHost?.let { host ->
                    scope.launch { host.showMessage(context.getString(deletedRes, state.title)) }
                }
                onBack()
            }
            state.saved -> {
                val template = if (state.isNew) createdRes else savedRes
                snackbarHost?.let { host ->
                    scope.launch { host.showMessage(context.getString(template, state.title)) }
                }
                onBack()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingIndicator(label = stringResource(R.string.loading_local_data))

            state.notFound -> EmptyState(
                icon = SoftIcons.Close,
                title = stringResource(R.string.goal_not_found_title),
                description = stringResource(R.string.goal_not_found_desc),
                actionLabel = stringResource(R.string.action_back),
                onActionClick = onBack,
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = Spacing.screenHorizontal),
            ) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::setTitle,
                    label = { Text(stringResource(R.string.goal_field_title)) },
                    placeholder = { Text(stringResource(R.string.goal_field_title_hint)) },
                    singleLine = true,
                    isError = state.titleError,
                    supportingText = if (state.titleError) {
                        { Text(stringResource(R.string.goal_error_title_required)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(Spacing.md))
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::setDescription,
                    label = { Text(stringResource(R.string.goal_field_description)) },
                    placeholder = { Text(stringResource(R.string.goal_field_description_hint)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldLabel(
                    text = stringResource(R.string.goal_field_source),
                    hint = stringResource(state.source.hintRes()),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    GoalProgressSource.entries.forEach { source ->
                        FilterChip(
                            selected = state.source == source,
                            onClick = { viewModel.setSource(source) },
                            label = { Text(stringResource(source.labelRes())) },
                        )
                    }
                }

                FieldLabel(stringResource(R.string.goal_field_target))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.targetInput,
                        onValueChange = viewModel::setTargetInput,
                        singleLine = true,
                        isError = state.targetError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = if (state.targetError) {
                            { Text(stringResource(R.string.goal_error_target_positive)) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(Spacing.md))
                    OutlinedTextField(
                        value = state.unit,
                        onValueChange = viewModel::setUnit,
                        singleLine = true,
                        label = { Text(stringResource(R.string.goal_field_unit)) },
                        placeholder = { Text(stringResource(R.string.goal_field_unit_hint)) },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (state.needsManualValue) {
                    FieldLabel(stringResource(R.string.goal_field_manual))
                    OutlinedTextField(
                        value = state.manualInput,
                        onValueChange = viewModel::setManualInput,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FieldLabel(stringResource(R.string.goal_field_period))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    GoalPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = state.period == period,
                            onClick = { viewModel.setPeriod(period) },
                            label = { Text(stringResource(period.labelRes())) },
                        )
                    }
                }

                FieldLabel(stringResource(R.string.goal_field_start))
                GoalDateRow(
                    date = state.startDate,
                    onClick = { picker = GoalDateField.START },
                )
                if (state.needsRange) {
                    FieldLabel(stringResource(R.string.goal_field_end))
                    GoalDateRow(
                        date = state.endDate,
                        onClick = { picker = GoalDateField.END },
                    )
                    if (state.rangeError) {
                        Text(
                            text = stringResource(R.string.goal_error_range),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xs),
                        )
                    }
                }

                FieldLabel(stringResource(R.string.goal_field_category))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = state.categoryId == null,
                        onClick = { viewModel.setCategory(null) },
                        label = { Text(stringResource(R.string.category_none)) },
                    )
                    state.categories.forEach { category ->
                        FilterChip(
                            selected = state.categoryId == category.id,
                            onClick = { viewModel.setCategory(category.id) },
                            label = { Text(category.name) },
                            leadingIcon = {
                                CategoryAvatar(
                                    colorArgb = category.colorArgb,
                                    iconKey = category.iconKey,
                                    size = Sizes.habitIcon,
                                    iconSize = Spacing.md,
                                )
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xl))
                PrimaryButton(text = stringResource(R.string.action_save), onClick = viewModel::save)

                if (!state.isNew) {
                    Spacer(modifier = Modifier.height(Spacing.md))
                    OutlinedButton(
                        onClick = { confirmingDelete = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Sizes.buttonHeight),
                    ) {
                        Text(
                            text = stringResource(R.string.action_delete_goal),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.xxl))
            }
        }
    }

    if (picker != null) {
        val initial = when (picker) {
            GoalDateField.START -> state.startDate
            else -> state.endDate ?: state.startDate
        }
        AppDatePickerDialog(
            initial = initial,
            onDismiss = { picker = null },
            onConfirm = { date ->
                if (picker == GoalDateField.START) viewModel.setStartDate(date) else viewModel.setEndDate(date)
                picker = null
            },
        )
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.goal_delete_title),
            message = stringResource(R.string.goal_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmingDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmingDelete = false },
            destructive = true,
        )
    }
}

private enum class GoalDateField { START, END }

/** 字段标题。hint 非空时在标题右侧挂问号，把"这个字段怎么算"的说明收进弹窗。 */
@Composable
private fun FieldLabel(text: String, hint: String? = null) {
    Row(
        modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hint != null) {
            AppInfoHint(text = hint)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalDateRow(date: LocalDate?, onClick: () -> Unit) {
    val today = LocalDate.now()
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Text(text = DateTimeFormat.relativeDate(date, today))
    }
}

internal fun GoalProgressSource.labelRes(): Int = when (this) {
    GoalProgressSource.TASK_COUNT -> R.string.goal_source_task
    GoalProgressSource.HABIT_COUNT -> R.string.goal_source_habit
    GoalProgressSource.MANUAL_VALUE -> R.string.goal_source_manual
}

internal fun GoalProgressSource.hintRes(): Int = when (this) {
    GoalProgressSource.TASK_COUNT -> R.string.goal_source_hint_task
    GoalProgressSource.HABIT_COUNT -> R.string.goal_source_hint_habit
    GoalProgressSource.MANUAL_VALUE -> R.string.goal_source_hint_manual
}

internal fun GoalPeriod.labelRes(): Int = when (this) {
    GoalPeriod.WEEK -> R.string.goal_period_week
    GoalPeriod.MONTH -> R.string.goal_period_month
    GoalPeriod.CUSTOM -> R.string.goal_period_custom
}

@Preview(showBackground = true)
@Composable
private fun GoalEditorPreview() {
    EfficiencyTheme { GoalEditorScreen(goalId = 0L, onBack = {}) }
}
