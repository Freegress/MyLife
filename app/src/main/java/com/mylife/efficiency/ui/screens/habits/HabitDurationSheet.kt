package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.ui.components.AmountPickerSheet
import com.mylife.efficiency.ui.components.RulerChip
import java.time.LocalDate

/** 沿用原习惯的单位和小数精度，不把按小时记录的历史数据解释为分钟。 */
@Composable
internal fun HabitDurationSheet(
    habit: Habit,
    date: LocalDate,
    recordedValue: Double?,
    onDismiss: () -> Unit,
    onRecord: (Double) -> Unit,
    onSkip: () -> Unit,
    onClear: () -> Unit,
) {
    val day = stringResource(R.string.habit_date_month_day, date.monthValue, date.dayOfMonth)
    AmountPickerSheet(
        title = stringResource(R.string.ruler_duration),
        hint = stringResource(R.string.habit_value_dialog_title_at, habit.name, day) +
            " · " + stringResource(R.string.habit_value_target, habit.targetLabel().orEmpty()),
        initial = habit.editableAmount(recordedValue ?: habit.targetValue),
        limits = 0..99_999_999, allowDecimal = true,
        unit = habit.unit.ifBlank { stringResource(R.string.ruler_minutes) },
        onDismiss = onDismiss, onConfirm = { onRecord(it.toDouble()) },
        extraActions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RulerChip(stringResource(R.string.action_skip_today), onClick = onSkip)
                if (recordedValue != null) RulerChip(stringResource(R.string.action_clear_record), onClick = onClear)
            }
        },
    )
}
