package com.mylife.efficiency.ui.screens.habits

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.ui.components.CategoryIcons
import com.mylife.efficiency.ui.components.PlanRow
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.LocalTime

@Composable
internal fun HabitRow(
    habit: Habit,
    cell: HabitDayCell,
    onOpen: () -> Unit,
    onCheckIn: (Habit, HabitDayCell) -> Unit,
) {
    val done = cell.state == HabitDayState.ACHIEVED
    val numeric = habit.recordType != HabitRecordType.CHECK
    val frequency = habitFrequency(habit.repeat.kind, daysOfMask(habit.repeat.daysMask))
    val reminder = habit.reminderMinutesOfDay?.let { DateTimeFormat.timeLabel(LocalTime.of(it / 60, it % 60)) }
    val status = when {
        cell.state == HabitDayState.OFF_PLAN -> stringResource(R.string.habit_not_today)
        cell.state == HabitDayState.SKIPPED -> stringResource(R.string.habit_state_skipped)
        numeric -> habit.editableAmount(cell.recordedValue ?: 0.0) + " / " + habit.targetLabel()
        else -> null
    }
    val action = when {
        !cell.enabled -> R.string.habit_detail_title
        numeric -> R.string.habit_edit_record
        done -> R.string.habit_undo_today
        else -> R.string.habit_check_today
    }
    val subtitle = listOfNotNull(status, reminder, frequency).joinToString(" · ")
    PlanRow(
        name = habit.name, subtitle = subtitle,
        icon = if (habit.iconKey.isBlank()) SoftIcons.Heart else CategoryIcons.of(habit.iconKey),
        iconLabel = stringResource(R.string.home_tag_habit), color = Color(habit.colorArgb),
        done = done, onClick = onOpen,
        onToggle = if (cell.enabled) ({ onCheckIn(habit, cell) }) else null,
        action = stringResource(action), openLabel = stringResource(R.string.habit_detail_title), valueEntry = numeric,
    )
}
