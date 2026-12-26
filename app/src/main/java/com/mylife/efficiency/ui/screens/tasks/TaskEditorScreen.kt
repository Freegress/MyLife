package com.mylife.efficiency.ui.screens.tasks

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

internal enum class TaskPanel { TIME, START, END, DUE, ESTIMATE, STYLE, NOTES, REMINDER, REMINDER_DATE, DELETE }

/** 该目的地本身是 Dialog。子面板只更新草稿，点卡片上的保存才写入任务。 */
@Composable
fun TaskEditorScreen(
    taskId: Long,
    onBack: () -> Unit,
    onOpenInCalendar: (Instant) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskEditorViewModel = viewModel(
        factory = remember(taskId) { AppViewModelFactory.taskEditor(taskId) },
        key = "task-editor-$taskId",
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var panel by rememberSaveable { mutableStateOf<TaskPanel?>(null) }
    val today = remember { LocalDate.now() }
    val focus = LocalFocusManager.current
    val close = { panel = null }
    LaunchedEffect(state.saved, state.deleted) {
        if (state.saved || state.deleted) onBack()
    }
    if (state.loading) {
        LoadingIndicator(modifier = modifier.padding(24.dp))
        return
    }
    if (state.notFound) {
        EmptyState(
            icon = SoftIcons.Close, title = stringResource(R.string.task_not_found_title),
            description = stringResource(R.string.task_not_found_desc),
            actionLabel = stringResource(R.string.action_back), onActionClick = onBack, modifier = modifier,
        )
        return
    }

    TaskCard(
        state, today, onTitle = viewModel::setTitle, onPriority = viewModel::setPriority,
        onPanel = {
            focus.clearFocus()
            panel = if (it == TaskPanel.REMINDER && state.dueDate == null &&
                state.plannedStartDate == null && state.plannedEndDate == null
            ) TaskPanel.REMINDER_DATE else it
        },
        onSave = viewModel::save, onCancel = onBack, modifier = modifier,
    )

    when (val active = panel) {
        null -> Unit
        TaskPanel.TIME -> TaskScheduleSheet(
            state, today, onDismiss = close, onOpen = { panel = it }, onRepeat = viewModel::setRepeat,
            onCalendar = {
                viewModel.plannedStartInstant()?.let { time ->
                    close()
                    onOpenInCalendar(time)
                }
            },
        )
        TaskPanel.STYLE -> EditorStyleSheet(
            state.categories, state.categoryId, state.iconKey, state.colorArgb, DefaultTaskColor, close,
        ) { category, icon, color ->
            viewModel.setStyle(category, icon, color)
            close()
        }
        TaskPanel.NOTES -> EditorNotesSheet(state.description, close) {
            viewModel.setDescription(it)
            close()
        }
        TaskPanel.START, TaskPanel.END, TaskPanel.DUE, TaskPanel.REMINDER_DATE -> {
            val forReminder = active == TaskPanel.REMINDER_DATE
            val backToTime = { panel = if (forReminder) null else TaskPanel.TIME }
            val date = when (active) {
                TaskPanel.START -> state.plannedStartDate
                TaskPanel.END -> state.plannedEndDate
                else -> state.dueDate
            }
            val time = when (active) {
                TaskPanel.START -> state.plannedStartTime
                TaskPanel.END -> state.plannedEndTime
                else -> state.dueTime
            }
            TaskTimePickerSheet(
                title = stringResource(when (active) {
                    TaskPanel.START -> R.string.task_card_start
                    TaskPanel.END -> R.string.task_planned_to
                    TaskPanel.REMINDER_DATE -> R.string.task_card_remind_time
                    else -> R.string.task_field_due
                }),
                initialDate = date ?: state.plannedStartDate ?: state.dueDate ?: today,
                initialTime = time ?: if (active == TaskPanel.END) LocalTime.of(10, 0) else LocalTime.of(9, 0),
                allowDateOnly = active == TaskPanel.DUE || forReminder,
                onDismiss = backToTime,
                onClear = if (date == null) null else ({
                    when (active) {
                        TaskPanel.START -> {
                            viewModel.setPlannedStart(null, null)
                            viewModel.setPlannedEnd(null, null)
                        }
                        TaskPanel.END -> viewModel.setPlannedEnd(null, null)
                        else -> viewModel.setDue(null, null)
                    }
                    backToTime()
                }),
                onConfirm = { day, clock ->
                    when (active) {
                        TaskPanel.START -> viewModel.setPlannedStartAndMaybeEnd(day, requireNotNull(clock))
                        TaskPanel.END -> viewModel.setPlannedEnd(day, clock)
                        else -> viewModel.setDue(day, clock)
                    }
                    panel = if (forReminder) TaskPanel.REMINDER else TaskPanel.TIME
                },
            )
        }
        TaskPanel.ESTIMATE -> MinutePickerSheet(
            title = stringResource(R.string.ruler_estimate), initial = state.estimatedMinutes.toIntOrNull() ?: 30,
            limits = 1..99_999, presets = listOf(15, 30, 45, 60, 90, 120),
            onClear = { viewModel.setEstimatedMinutes(""); panel = TaskPanel.TIME },
            onConfirm = { viewModel.setEstimatedMinutes(it.toString()); panel = TaskPanel.TIME },
            onDismiss = { panel = TaskPanel.TIME },
        )
        TaskPanel.REMINDER -> ReminderOffsetSheet(
            title = stringResource(when {
                state.dueDate != null -> R.string.task_card_remind_due
                state.plannedStartDate != null -> R.string.task_card_remind_start
                else -> R.string.task_card_remind_end
            }),
            offset = state.reminderOffsetMinutes, onDismiss = close,
            onSelect = { viewModel.setReminderOffset(it); close() },
        )
        TaskPanel.DELETE -> ConfirmDialog(
            title = stringResource(R.string.task_delete_title),
            message = stringResource(R.string.task_delete_message, state.title),
            confirmLabel = stringResource(R.string.action_delete), destructive = true,
            onConfirm = { close(); viewModel.delete() }, onDismiss = close,
        )
    }
}
