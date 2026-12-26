package com.mylife.efficiency.ui.screens.tasks

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.ui.components.*
import com.mylife.efficiency.ui.util.taskTimeLabel
import com.mylife.efficiency.ui.theme.badgeColor
import java.time.LocalDate

@Composable
internal fun TaskCard(
    state: TaskEditorUiState,
    today: LocalDate,
    onTitle: (String) -> Unit,
    onPriority: (Priority) -> Unit,
    onPanel: (TaskPanel) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val iconKey = state.iconKey ?: category?.iconKey
    val customStyle = category != null || state.iconKey != null || state.colorArgb != null
    val priority = state.priority
    val priorityText = stringResource(when (priority) {
        Priority.LOW -> R.string.priority_low
        Priority.MEDIUM -> R.string.priority_medium
        Priority.HIGH -> R.string.priority_high
        Priority.URGENT -> R.string.priority_urgent
    })
    val time = taskTimeLabel(
        today, state.plannedStartDate, state.plannedStartTime, state.plannedEndDate, state.plannedEndTime,
        state.dueDate, state.dueTime, state.repeat.kind, state.estimatedMinutes.toIntOrNull(),
    )
    val header = stringResource(if (state.isNew) R.string.task_new_title else R.string.task_edit_title)
    val error = when {
        state.titleError -> R.string.task_error_title_required
        state.timeError -> R.string.task_error_time_range
        state.estimateError -> R.string.task_error_estimate
        state.saveError -> R.string.task_card_save_error
        else -> null
    }
    FloatingEditorCard(
        header = header, title = state.title, titleLabel = stringResource(R.string.task_field_title),
        placeholder = stringResource(R.string.task_input_title),
        subtitle = time.ifEmpty { stringResource(R.string.task_unscheduled) },
        onTitle = onTitle, onSubtitle = { onPanel(TaskPanel.TIME) },
        onNotes = { onPanel(TaskPanel.NOTES) }, hasNotes = state.description.isNotBlank(),
        onSave = onSave, onCancel = onCancel, modifier = modifier,
        onDelete = if (state.isNew) null else ({ onPanel(TaskPanel.DELETE) }),
        saving = state.saving, error = error?.let { stringResource(it) },
    ) { palette ->
        EditorAction(SoftIcons.Clock, stringResource(R.string.task_card_time),
            if (time.isEmpty()) palette.glass else palette.content) { onPanel(TaskPanel.TIME) }
        EditorAction(
            iconKey?.let(CategoryIcons::of) ?: SoftIcons.Category,
            category?.name ?: stringResource(R.string.task_field_category),
            if (customStyle) Color(state.colorArgb ?: category?.colorArgb ?: DefaultTaskColor) else palette.glass,
        ) { onPanel(TaskPanel.STYLE) }
        EditorAction(SoftIcons.Flag, stringResource(R.string.task_card_priority, priorityText),
            priority.badgeColor(palette.glass)) { onPriority(Priority.entries[(priority.ordinal + 1) % Priority.entries.size]) }
        EditorAction(SoftIcons.Bell,
            if (state.reminderOffsetMinutes == null) stringResource(R.string.task_field_reminder)
            else reminderLabel(state.reminderOffsetMinutes),
            if (state.reminderOffsetMinutes == null) palette.glass else palette.content,
        ) { onPanel(TaskPanel.REMINDER) }
    }
}
