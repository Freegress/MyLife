package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.ui.components.AmountPickerSheet
import com.mylife.efficiency.ui.components.CardSheet
import com.mylife.efficiency.ui.components.EditorChoice
import com.mylife.efficiency.ui.components.SoftIcons
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
internal fun habitFrequency(kind: RepeatKind, days: Set<DayOfWeek>): String {
    val labels = stringResource(R.string.habit_weekday_short)
    return when {
        kind != RepeatKind.WEEKLY || days.size == 7 || days.isEmpty() -> stringResource(R.string.habit_repeat_daily)
        else -> stringResource(R.string.habit_repeat_weekly) +
            days.sorted().joinToString("、") { labels[it.value - 1].toString() }
    }
}

@Composable
internal fun HabitRepeatSheet(
    state: HabitEditorUiState,
    onDismiss: () -> Unit,
    onConfirm: (RepeatKind, Set<DayOfWeek>) -> Unit,
) {
    var weekly by rememberSaveable { mutableStateOf(state.repeatKind == RepeatKind.WEEKLY) }
    var mask by rememberSaveable {
        mutableIntStateOf(when {
            state.repeatDays.isNotEmpty() -> state.repeatDays.sumOf { 1 shl (it.value - 1) }
            weekly -> 127
            else -> 1 shl (LocalDate.now().dayOfWeek.value - 1)
        })
    }
    CardSheet(stringResource(R.string.habit_field_repeat), onDismiss, {
        if (!weekly || mask != 0) onConfirm(
            if (weekly) RepeatKind.WEEKLY else RepeatKind.DAILY,
            if (weekly) daysOfMask(mask) else emptySet(),
        )
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorChoice(stringResource(R.string.habit_repeat_daily), !weekly, Modifier.weight(1f)) { weekly = false }
            EditorChoice(stringResource(R.string.habit_repeat_weekly), weekly, Modifier.weight(1f)) { weekly = true }
        }
        if (weekly) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stringResource(R.string.habit_weekday_short).forEachIndexed { index, day ->
                    val bit = 1 shl index
                    EditorChoice(day.toString(), mask and bit != 0, Modifier.weight(1f)) { mask = mask xor bit }
                }
            }
            if (mask == 0) Text(stringResource(R.string.habit_card_select_days),
                modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun HabitGoalSheet(
    state: HabitEditorUiState,
    onDismiss: () -> Unit,
    onConfirm: (HabitRecordType, String, String) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(state.recordType) }
    var target by rememberSaveable { mutableStateOf(state.targetInput) }
    var unit by rememberSaveable { mutableStateOf(state.unit) }
    var pickingDuration by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val minutes = stringResource(R.string.ruler_minutes)
    val times = stringResource(R.string.habit_card_count_unit)
    val duration = type == HabitRecordType.DURATION
    val valid = type == HabitRecordType.CHECK || target.toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true

    if (pickingDuration) {
        AmountPickerSheet(
            title = stringResource(R.string.habit_field_target), initial = target.ifBlank { "30" },
            limits = 1..99_999_999, unit = unit.ifBlank { minutes }, allowDecimal = true,
            onDismiss = { pickingDuration = false },
            onConfirm = { target = it; pickingDuration = false },
        )
        return
    }
    CardSheet(stringResource(R.string.habit_field_type), onDismiss, {
        if (valid) onConfirm(type, target, if (duration) unit.ifBlank { minutes } else unit)
        else showError = true
    }) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HabitRecordType.entries.forEach { option ->
                val label = when (option) {
                    HabitRecordType.CHECK -> R.string.habit_type_check
                    HabitRecordType.COUNT -> R.string.habit_type_count
                    HabitRecordType.DURATION -> R.string.habit_type_duration
                    HabitRecordType.VALUE -> R.string.habit_type_value
                }
                EditorChoice(stringResource(label), option == type) {
                    if (type != option) {
                        type = option
                        showError = false
                        target = when (option) {
                            state.recordType -> state.targetInput
                            HabitRecordType.DURATION -> "30"
                            HabitRecordType.COUNT -> "1"
                            else -> ""
                        }
                        unit = when (option) {
                            state.recordType -> state.unit
                            HabitRecordType.DURATION -> minutes
                            HabitRecordType.COUNT -> times
                            else -> ""
                        }
                    }
                }
            }
        }
        if (type != HabitRecordType.CHECK) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (duration) {
                    OutlinedButton(
                        onClick = { pickingDuration = true }, modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Icon(SoftIcons.Clock, null, Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(target.ifBlank { stringResource(R.string.habit_field_target) }, fontSize = 16.sp)
                    }
                } else {
                    OutlinedTextField(
                        value = target,
                        onValueChange = { raw ->
                            val input = raw.replace(',', '.')
                            if (input.length <= 8 && input.all { it in '0'..'9' || it == '.' } &&
                                input.count { it == '.' } <= 1) target = input
                        },
                        label = { Text(stringResource(R.string.habit_field_target)) },
                        isError = showError && !valid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(18.dp),
                    )
                }
                OutlinedTextField(
                    value = unit, onValueChange = { unit = it.take(8) },
                    label = { Text(stringResource(R.string.habit_field_unit)) },
                    modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(18.dp),
                )
            }
            if (showError && !valid) Text(stringResource(R.string.habit_card_hint), color = MaterialTheme.colorScheme.error)
        }
    }
}
