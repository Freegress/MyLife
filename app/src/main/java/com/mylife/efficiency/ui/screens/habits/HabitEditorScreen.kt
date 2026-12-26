package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.*
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.LocalTime

private enum class HabitPanel { REPEAT, STYLE, GOAL, REMINDER, NOTES, ARCHIVE, DELETE }

@Composable
fun HabitEditorScreen(
    habitId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HabitEditorViewModel = viewModel(factory = AppViewModelFactory.habitEditor(habitId)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var panel by rememberSaveable { mutableStateOf<HabitPanel?>(null) }
    val open: (HabitPanel) -> Unit = { focus.clearFocus(); panel = it }
    val close = { panel = null }

    LaunchedEffect(state.saved, state.deleted) {
        if (state.saved || state.deleted) onBack()
    }
    if (state.loading) {
        LoadingIndicator(label = stringResource(R.string.loading_local_data), modifier = modifier.padding(24.dp))
        return
    }
    if (state.notFound) {
        EmptyState(
            icon = SoftIcons.Heart, title = stringResource(R.string.habit_not_found_title),
            description = stringResource(R.string.habit_not_found_desc), actionLabel = stringResource(R.string.action_back),
            onActionClick = onBack, modifier = modifier,
        )
        return
    }

    val category = state.categories.firstOrNull { it.id == state.categoryId }
    val styled = category != null || state.iconKey.isNotBlank() || state.colorArgb != DEFAULT_HABIT_COLOR
    val weekly = state.repeatKind == RepeatKind.WEEKLY
    val frequency = habitFrequency(state.repeatKind, state.repeatDays)
    val goal = if (state.needsTarget) {
        listOf(state.targetInput, state.unit).filter { it.isNotBlank() }.joinToString(" ")
    } else stringResource(R.string.habit_type_check)
    val reminder = state.reminderTime?.let(DateTimeFormat::timeLabel)
    FloatingEditorCard(
        header = stringResource(if (state.isNew) R.string.habit_new_title else R.string.habit_edit_title),
        title = state.name, titleLabel = stringResource(R.string.habit_field_name),
        placeholder = stringResource(R.string.habit_card_placeholder),
        subtitle = listOfNotNull(frequency, goal, reminder).joinToString(" · "),
        onTitle = viewModel::setName, onSubtitle = { open(HabitPanel.REPEAT) },
        onNotes = { open(HabitPanel.NOTES) }, hasNotes = state.description.isNotBlank(),
        onSave = viewModel::save, onCancel = onBack, modifier = modifier, saving = state.saving,
        onDelete = if (state.isNew) null else ({ open(HabitPanel.DELETE) }),
        onArchive = if (state.isNew) null else ({ open(HabitPanel.ARCHIVE) }),
        error = state.nameError ?: state.targetError ?: state.repeatError ?:
            if (state.saveError) stringResource(R.string.habit_card_save_failed) else null,
    ) { palette ->
        EditorAction(SoftIcons.Repeat, stringResource(R.string.habit_field_repeat),
            if (weekly) palette.content else palette.glass) { open(HabitPanel.REPEAT) }
        EditorAction(
            when {
                state.iconKey.isNotBlank() -> CategoryIcons.of(state.iconKey)
                styled -> SoftIcons.Heart
                else -> SoftIcons.Category
            },
            category?.name ?: stringResource(R.string.habit_field_category),
            if (styled) Color(state.colorArgb) else palette.glass,
        ) { open(HabitPanel.STYLE) }
        EditorAction(
            when (state.recordType) {
                HabitRecordType.CHECK -> SoftIcons.Flag
                HabitRecordType.DURATION -> SoftIcons.Clock
                HabitRecordType.COUNT -> SoftIcons.Stats
                HabitRecordType.VALUE -> SoftIcons.Bolt
            },
            stringResource(R.string.habit_card_goal),
            if (state.needsTarget) palette.content else palette.glass,
        ) { open(HabitPanel.GOAL) }
        EditorAction(SoftIcons.Bell, reminder ?: stringResource(R.string.habit_card_reminder),
            if (reminder != null) palette.content else palette.glass) { open(HabitPanel.REMINDER) }
    }

    when (panel) {
        null -> Unit
        HabitPanel.REPEAT -> HabitRepeatSheet(state, close) { kind, days ->
            viewModel.setRepeat(kind, days)
            close()
        }
        HabitPanel.STYLE -> EditorStyleSheet(
            categories = state.categories, initialCategory = state.categoryId,
            initialIcon = state.iconKey.takeIf { it.isNotBlank() },
            initialColor = state.colorArgb.takeIf { styled }, fallbackColor = DEFAULT_HABIT_COLOR,
            onDismiss = close,
        ) { categoryId, icon, color ->
            viewModel.setStyle(categoryId, icon, color)
            close()
        }
        HabitPanel.GOAL -> HabitGoalSheet(state, close) { type, target, unit ->
            viewModel.setGoal(type, target, unit)
            close()
        }
        HabitPanel.NOTES -> EditorNotesSheet(state.description, close) {
            viewModel.setDescription(it)
            close()
        }
        HabitPanel.REMINDER -> AppTimePickerDialog(
            title = stringResource(R.string.habit_field_reminder),
            initial = state.reminderTime ?: LocalTime.of(9, 0), onDismiss = close,
            onConfirm = { viewModel.setReminderTime(it); close() },
            dateActions = {
                Row(Modifier.fillMaxWidth()) {
                    RulerChip(stringResource(R.string.reminder_none)) { viewModel.setReminderTime(null); close() }
                }
            },
        )
        HabitPanel.ARCHIVE -> ConfirmDialog(
            title = stringResource(R.string.habit_archive_title),
            message = stringResource(R.string.habit_archive_message, state.name),
            confirmLabel = stringResource(R.string.action_archive_habit),
            onConfirm = { close(); viewModel.setArchived(true) }, onDismiss = close,
        )
        HabitPanel.DELETE -> ConfirmDialog(
            title = stringResource(R.string.habit_delete_title),
            message = stringResource(R.string.habit_delete_message, state.name),
            confirmLabel = stringResource(R.string.action_delete), destructive = true,
            onConfirm = { close(); viewModel.delete() }, onDismiss = close,
        )
    }
}
