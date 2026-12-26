package com.mylife.efficiency.ui.screens.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.ui.components.CardSheet
import com.mylife.efficiency.ui.components.EditorChoice
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.LocalDate

@Composable
internal fun TaskScheduleSheet(
    state: TaskEditorUiState,
    today: LocalDate,
    onDismiss: () -> Unit,
    onOpen: (TaskPanel) -> Unit,
    onRepeat: (Repeat) -> Unit,
    onCalendar: () -> Unit,
) {
    CardSheet(stringResource(R.string.task_card_time), onDismiss, onDismiss) {
        ScheduleField(
            SoftIcons.Clock, stringResource(R.string.task_card_start),
            DateTimeFormat.dateTimeLabel(state.plannedStartDate, state.plannedStartTime, today),
        ) { onOpen(TaskPanel.START) }
        ScheduleField(
            SoftIcons.Stop, stringResource(R.string.task_planned_to),
            DateTimeFormat.dateTimeLabel(state.plannedEndDate, state.plannedEndTime, today),
        ) { onOpen(TaskPanel.END) }
        if (state.timeError) {
            Text(stringResource(R.string.task_error_time_range), color = MaterialTheme.colorScheme.error)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(SoftIcons.Repeat, null, Modifier.size(20.dp))
            Text(stringResource(R.string.task_card_repeat), fontSize = 14.sp, modifier = Modifier.padding(start = 9.dp, end = 10.dp))
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                RepeatKind.entries.forEach { kind ->
                    val label = when (kind) {
                        RepeatKind.NONE -> R.string.calendar_repeat_none
                        RepeatKind.DAILY -> R.string.calendar_repeat_daily
                        RepeatKind.WEEKLY -> R.string.calendar_repeat_weekly
                    }
                    EditorChoice(stringResource(label), state.repeat.kind == kind) {
                        if (state.repeat.kind != kind) onRepeat(when (kind) {
                            RepeatKind.NONE -> Repeat.none
                            RepeatKind.DAILY -> Repeat.daily()
                            RepeatKind.WEEKLY -> Repeat.weekly((state.plannedStartDate ?: state.dueDate ?: today).dayOfWeek)
                        })
                    }
                }
            }
        }
        if (state.repeat.kind == RepeatKind.WEEKLY) {
            val mask = state.repeat.daysMask.takeUnless { it == 0 } ?: 127
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stringResource(R.string.task_weekdays).forEachIndexed { index, day ->
                    val bit = 1 shl index
                    EditorChoice(day.toString(), mask and bit != 0, Modifier.weight(1f)) {
                        val next = mask xor bit
                        if (next != 0) onRepeat(Repeat.weeklyMask(next))
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ScheduleField(
            SoftIcons.Calendar, stringResource(R.string.task_field_due),
            DateTimeFormat.dateTimeLabel(state.dueDate, state.dueTime, today),
        ) { onOpen(TaskPanel.DUE) }
        ScheduleField(
            SoftIcons.Ruler, stringResource(R.string.ruler_estimate),
            if (state.estimatedMinutes.isEmpty()) DateTimeFormat.NO_DATE
            else stringResource(R.string.ruler_amount, state.estimatedMinutes, stringResource(R.string.ruler_minutes)),
        ) { onOpen(TaskPanel.ESTIMATE) }
        if (!state.isNew && state.plannedStartDate != null) {
            TextButton(onClick = onCalendar) { Text(stringResource(R.string.task_open_in_calendar)) }
        }
    }
}

@Composable
private fun ScheduleField(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Text(title, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 9.dp))
        Spacer(Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(SoftIcons.Next, null, Modifier.size(19.dp))
    }
}
