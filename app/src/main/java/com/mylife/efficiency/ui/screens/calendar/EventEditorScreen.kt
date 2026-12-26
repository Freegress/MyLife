package com.mylife.efficiency.ui.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AppDatePickerDialog
import com.mylife.efficiency.ui.components.AppTimePickerDialog
import com.mylife.efficiency.ui.components.CategoryColorPicker
import com.mylife.efficiency.ui.components.ConfirmDialog
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.PrimaryButton
import com.mylife.efficiency.ui.components.ReminderOffsetSheet
import com.mylife.efficiency.ui.components.reminderLabel
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** 哪个字段正在选日期/时刻。 */
private enum class EventTimeField { START_TIME, END_TIME, START_DATE, END_DATE }

/**
 * 日程创建/编辑页。
 *
 * 时间可靠性优先于花哨：日期与时刻分成两个按钮，全天用开关整体覆盖，
 * 结束早于开始会当场报错并且不写入数据库（校验在 ViewModel 里，界面只显示结论）。
 */
@Composable
fun EventEditorScreen(
    eventId: Long,
    initialStartMillis: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EventEditorViewModel = viewModel(
        factory = remember(eventId, initialStartMillis) {
            AppViewModelFactory.eventEditor(eventId, initialStartMillis)
        },
        key = "event-editor-" + eventId.toString(),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHost.current
    val context = LocalContext.current
    var datePicker by remember { mutableStateOf<EventTimeField?>(null) }
    var offsetPicker by rememberSaveable { mutableStateOf(false) }
    var timePicker by rememberSaveable { mutableStateOf<EventTimeField?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved, state.deleted) {
        if (state.deleted) {
            snackbarHost?.showMessage(context.getString(R.string.event_toast_deleted))
            onBack()
        } else if (state.saved) {
            snackbarHost?.showMessage(context.getString(R.string.event_toast_saved))
            onBack()
        }
    }

    if (state.loading) {
        LoadingIndicator(modifier = modifier.fillMaxSize())
        return
    }
    if (state.notFound) {
        EmptyState(
            icon = SoftIcons.Close,
            title = stringResource(R.string.event_not_found_title),
            description = stringResource(R.string.event_not_found_desc),
            modifier = modifier.fillMaxSize(),
            actionLabel = stringResource(R.string.action_back),
            onActionClick = onBack,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = Spacing.screenHorizontal),
    ) {
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::setTitle,
            label = { Text(stringResource(R.string.event_field_title)) },
            isError = state.titleError,
            supportingText = if (state.titleError) {
                { Text(stringResource(R.string.event_error_title_required)) }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.lg),
        )

        OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::setDescription,
            label = { Text(stringResource(R.string.event_field_description)) },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.md),
        )

        OutlinedTextField(
            value = state.location,
            onValueChange = viewModel::setLocation,
            label = { Text(stringResource(R.string.event_field_location)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.md),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.event_field_all_day),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = state.allDay, onCheckedChange = viewModel::setAllDay)
        }

        FieldLabel(stringResource(R.string.event_field_start))
        EventPickerRow(
            date = state.startDate,
            time = if (state.allDay) null else state.startTime,
            onPickDate = { datePicker = EventTimeField.START_DATE },
            onPickTime = { timePicker = EventTimeField.START_TIME },
        )

        FieldLabel(stringResource(R.string.event_field_end))
        EventPickerRow(
            date = state.endDate,
            time = if (state.allDay) null else state.endTime,
            onPickDate = { datePicker = EventTimeField.END_DATE },
            onPickTime = { timePicker = EventTimeField.END_TIME },
        )

        if (state.timeError) {
            Text(
                text = stringResource(R.string.event_error_time_range),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xs),
            )
        }

        FieldLabel(stringResource(R.string.event_field_reminder))
        OutlinedButton(onClick = { offsetPicker = true }) {
            Text(reminderLabel(state.reminderOffsetMinutes))
        }
        Text(
            text = stringResource(R.string.event_reminder_hint),
            modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xxs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FieldLabel(stringResource(R.string.event_field_repeat))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            RepeatKind.entries.forEach { kind ->
                FilterChip(
                    selected = state.repeatKind == kind,
                    onClick = { viewModel.setRepeatKind(kind) },
                    label = { Text(stringResource(kind.labelRes())) },
                )
            }
        }
        if (state.repeatKind == RepeatKind.WEEKLY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in state.repeatDays,
                        onClick = { viewModel.toggleRepeatDay(day) },
                        label = {
                            Text(day.getDisplayName(TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE))
                        },
                    )
                }
            }
            if (state.repeatError) {
                Text(
                    text = stringResource(R.string.event_error_repeat_weekly),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xs),
                )
            }
        }

        FieldLabel(stringResource(R.string.event_field_color))
        CategoryColorPicker(
            selected = state.colorArgb ?: CategoryPalette.fallback,
            onSelect = viewModel::setColor,
        )

        if (state.taskId != null) {
            Text(
                text = stringResource(R.string.event_task_link),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.md),
            )
        }

        Spacer(Modifier.height(Spacing.xl))
        PrimaryButton(text = stringResource(R.string.action_save), onClick = viewModel::save)

        if (!state.isNew) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.md)
                    .height(Sizes.buttonHeight),
            ) {
                Text(
                    text = stringResource(R.string.event_delete_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
    }

    datePicker?.let { field ->
        val initial = when (field) {
            EventTimeField.START_DATE -> state.startDate
            EventTimeField.END_DATE -> state.endDate
            else -> state.startDate
        }
        AppDatePickerDialog(
            initial = initial,
            onDismiss = { datePicker = null },
            onConfirm = { date ->
                when (field) {
                    EventTimeField.START_DATE -> viewModel.setStartDate(date)
                    EventTimeField.END_DATE -> viewModel.setEndDate(date)
                    else -> Unit
                }
                datePicker = null
            },
        )
    }

    if (offsetPicker) {
        ReminderOffsetSheet(
            offset = state.reminderOffsetMinutes,
            onDismiss = { offsetPicker = false },
            onSelect = { viewModel.setReminderOffset(it); offsetPicker = false },
        )
    }
    timePicker?.let { field ->
        val initial = when (field) {
            EventTimeField.START_TIME -> state.startTime ?: LocalTime.of(9, 0)
            else -> state.endTime ?: LocalTime.of(10, 0)
        }
        AppTimePickerDialog(
            title = stringResource(if (field == EventTimeField.START_TIME) R.string.event_field_start else R.string.event_field_end),
            initial = initial,
            onDismiss = { timePicker = null },
            onConfirm = { time ->
                when (field) {
                    EventTimeField.START_TIME -> viewModel.setStartTime(time)
                    EventTimeField.END_TIME -> viewModel.setEndTime(time)
                    else -> Unit
                }
                timePicker = null
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.event_delete_title),
            message = stringResource(R.string.event_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xs),
    )
}

@Composable
private fun EventPickerRow(
    date: LocalDate,
    time: LocalTime?,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        OutlinedButton(
            onClick = onPickDate,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .height(Sizes.buttonHeight),
        ) {
            Text("${date.monthValue} 月 ${date.dayOfMonth} 日")
        }
        OutlinedButton(
            onClick = onPickTime,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .height(Sizes.buttonHeight),
        ) {
            Text(
                text = time?.let { "%02d:%02d".format(it.hour, it.minute) }
                    ?: stringResource(R.string.action_pick_time),
                color = if (time == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

private fun RepeatKind.labelRes(): Int = when (this) {
    RepeatKind.NONE -> R.string.calendar_repeat_none
    RepeatKind.DAILY -> R.string.calendar_repeat_daily
    RepeatKind.WEEKLY -> R.string.calendar_repeat_weekly
}

@Preview(showBackground = true)
@Composable
private fun EventEditorScreenPreview() {
    EfficiencyTheme {
        EventEditorScreen(eventId = 0L, initialStartMillis = 0L, onBack = {})
    }
}
