package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.ui.theme.Spacing
import java.time.LocalDate

/** 直接勾选或打开数值面板。只改变记录与进度，不发送弹条。 */
@Composable
internal fun rememberHabitCheckIn(recorder: HabitRecorder): (Habit, HabitDayCell) -> Unit {
    var pendingEntry by remember { mutableStateOf<PendingEntry?>(null) }
    pendingEntry?.let { entry ->
        HabitValueDialog(
            habit = entry.habit,
            date = entry.date,
            recordedValue = entry.recordedValue,
            onDismiss = { pendingEntry = null },
            onConfirm = { value ->
                recorder.recordValue(entry.habit, entry.date, value)
                pendingEntry = null
            },
            onSkip = {
                recorder.skip(entry.habit, entry.date)
                pendingEntry = null
            },
            onClear = {
                recorder.clear(entry.habit, entry.date)
                pendingEntry = null
            },
        )
    }
    return { habit, cell ->
        if (cell.enabled) {
            if (habit.recordType == HabitRecordType.CHECK) recorder.toggleCheck(habit, cell.date)
            else pendingEntry = PendingEntry(habit, cell.date, cell.recordedValue)
        }
    }
}

/**
 * 数值型打卡弹窗：填实际值，达标与否由目标值决定。
 *
 * 标题带上日期：横滑补记历史时，只有习惯名分不清点的是哪一天。
 */
@Composable
private fun HabitValueDialog(
    habit: Habit,
    date: LocalDate,
    recordedValue: Double?,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
    onSkip: () -> Unit,
    onClear: () -> Unit,
) {
    if (habit.recordType == HabitRecordType.DURATION) {
        HabitDurationSheet(habit, date, recordedValue, onDismiss, onConfirm, onSkip, onClear)
        return
    }
    var input by rememberSaveable(habit.id, date) { mutableStateOf(recordedValue?.let { habit.editableAmount(it) }.orEmpty()) }
    val parsed = input.toDoubleOrNull()
    val target = habit.targetValue
    val valid = parsed != null && parsed >= 0.0
    val dateLabel = stringResource(R.string.habit_date_month_day, date.monthValue, date.dayOfMonth)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.habit_value_dialog_title_at, habit.name, dateLabel)) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        input = raw.filter { ch -> ch.isDigit() || ch == '.' }.take(8)
                    },
                    label = { Text(stringResource(R.string.habit_field_value)) },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.habit_value_progress,
                                formatHabitValue(parsed ?: 0.0),
                                habit.targetLabel() ?: formatHabitValue(target),
                            ),
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TextButton(onClick = onSkip) {
                        Text(stringResource(R.string.action_skip_today))
                    }
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.action_clear_record))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { parsed?.let(onConfirm) },
                enabled = valid,
            ) {
                Text(stringResource(R.string.action_record))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** 等着填数值的那一格：数值型习惯打卡前先攒在这里。 */
private data class PendingEntry(
    val habit: Habit,
    val date: LocalDate,
    val recordedValue: Double?,
)
