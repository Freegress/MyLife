package com.mylife.efficiency.ui.screens.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AppInfoHint
import com.mylife.efficiency.ui.components.ConfirmDialog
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

/**
 * 目标详情：进度、口径说明、关联数据。
 *
 * 口径说明必须一直可见——用户看到的百分比要能自己解释清楚，
 * 所以「怎么算」写在这里，而不是塞进帮助页。
 */
@Composable
fun GoalDetailScreen(
    goalId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GoalDetailViewModel = viewModel(
        factory = remember(goalId) { AppViewModelFactory.goalDetail(goalId) },
        key = "goal-detail-" + goalId.toString(),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var picking by remember { mutableStateOf<GoalLinkTarget?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }

    val deletedRes = R.string.goal_toast_deleted

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            val title = state.goal?.name.orEmpty()
            snackbarHost?.let { host ->
                scope.launch { host.showMessage(context.getString(deletedRes, title)) }
            }
            onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingIndicator(label = stringResource(R.string.loading_local_data))

            state.goal == null -> EmptyState(
                icon = SoftIcons.Close,
                title = stringResource(R.string.goal_not_found_title),
                description = stringResource(R.string.goal_not_found_desc),
                actionLabel = stringResource(R.string.action_back),
                onActionClick = onBack,
            )

            else -> {
                val goal = state.goal ?: return@Box
                val progress = state.progress ?: return@Box
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.screenHorizontal),
                ) {
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(Spacing.lg)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = goal.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                GoalHealthBadge(state.health)
                            }
                            if (goal.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(Spacing.sm))
                                Text(
                                    text = goal.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(Spacing.md))
                            Text(
                                text = stringResource(
                                    R.string.goal_progress_amount,
                                    formatGoalValue(progress.achieved),
                                    formatGoalValue(progress.target),
                                    goalUnitLabel(goal),
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(Spacing.sm))
                            LinearProgressIndicator(
                                progress = { progress.ratio },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(Spacing.md))
                            // 周期标签 + 问号：进度怎么算的（口径 + 不落库）收进弹窗。
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(
                                        R.string.goal_window_label,
                                        DateTimeFormat.monthDayOf(state.window?.from ?: goal.startDate),
                                        DateTimeFormat.monthDayOf(state.window?.to ?: goal.startDate),
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                AppInfoHint(
                                    text = goalSourceLabel(goal) + "。" +
                                        stringResource(R.string.goal_progress_hint),
                                )
                            }
                        }
                    }

                    if (state.needsManualValue) {
                        FieldLabel(stringResource(R.string.goal_field_manual))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(
                                    R.string.goal_manual_current,
                                    formatGoalValue(goal.manualValue),
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = { viewModel.addManualDelta(-1.0) }) {
                                Text(stringResource(R.string.action_reduce_one))
                            }
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            OutlinedButton(onClick = { viewModel.addManualDelta(1.0) }) {
                                Text(stringResource(R.string.action_add_one))
                            }
                        }
                    }

                    FieldLabel(
                        text = stringResource(R.string.goal_linked_tasks),
                        hint = stringResource(R.string.goal_no_links),
                    )
                    // 没有关联时不铺一行灰字：问号弹窗里已经说了"进度会一直是 0"。
                    state.linkedTasks.forEach { task ->
                        LinkRow(
                            title = task.title,
                            onUnlink = { viewModel.unlinkTask(task.id) },
                        )
                    }
                    TextButton(onClick = { picking = GoalLinkTarget.TASK }) {
                        Icon(SoftIcons.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(stringResource(R.string.action_link_tasks))
                    }

                    FieldLabel(
                        text = stringResource(R.string.goal_linked_habits),
                        hint = stringResource(R.string.goal_no_links),
                    )
                    state.linkedHabits.forEach { habit ->
                        LinkRow(
                            title = habit.name,
                            onUnlink = { viewModel.unlinkHabit(habit.id) },
                        )
                    }
                    TextButton(onClick = { picking = GoalLinkTarget.HABIT }) {
                        Icon(SoftIcons.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(stringResource(R.string.action_link_habits))
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton(
                            onClick = {
                                val next = if (goal.status == GoalStatus.PAUSED) {
                                    GoalStatus.ACTIVE
                                } else {
                                    GoalStatus.PAUSED
                                }
                                viewModel.setStatus(next)
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (goal.status == GoalStatus.PAUSED) {
                                        R.string.action_resume
                                    } else {
                                        R.string.action_pause
                                    },
                                ),
                            )
                        }
                        OutlinedButton(onClick = { viewModel.setStatus(GoalStatus.COMPLETED) }) {
                            Text(stringResource(R.string.action_complete))
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))
                    PrimaryButton(
                        text = stringResource(R.string.action_edit),
                        onClick = { onEdit(goal.id) },
                    )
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
                    Spacer(modifier = Modifier.height(Spacing.xxl))
                }
            }
        }
    }

    when (picking) {
        GoalLinkTarget.TASK -> LinkPickerDialog(
            title = stringResource(R.string.goal_link_tasks_title),
            emptyLabel = stringResource(R.string.goal_no_available_tasks),
            items = state.availableTasks.map { it.id to it.title },
            onPick = { id ->
                viewModel.linkTasks(listOf(id))
                picking = null
            },
            onDismiss = { picking = null },
        )

        GoalLinkTarget.HABIT -> LinkPickerDialog(
            title = stringResource(R.string.goal_link_habits_title),
            emptyLabel = stringResource(R.string.goal_no_available_habits),
            items = state.availableHabits.map { it.id to it.name },
            onPick = { id ->
                viewModel.linkHabits(listOf(id))
                picking = null
            },
            onDismiss = { picking = null },
        )

        null -> Unit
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

private enum class GoalLinkTarget { TASK, HABIT }

/** 字段标题。hint 非空时在标题右侧挂问号，说明文字不再单独占一行灰字。 */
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

@Composable
private fun LinkRow(title: String, onUnlink: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUnlink) {
            Text(stringResource(R.string.action_delete))
        }
    }
}

@Composable
private fun LinkPickerDialog(
    title: String,
    emptyLabel: String,
    items: List<Pair<Long, String>>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (items.isEmpty()) {
                    Text(
                        text = emptyLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    items.forEach { (id, label) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(id) }
                                .padding(vertical = Spacing.md),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun GoalDetailPreview() {
    EfficiencyTheme { GoalDetailScreen(goalId = 0L, onBack = {}, onEdit = {}) }
}
