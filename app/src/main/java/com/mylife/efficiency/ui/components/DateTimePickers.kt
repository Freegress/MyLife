package com.mylife.efficiency.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mylife.efficiency.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * 日期选择。Material3 的 DatePicker 用 UTC 毫秒表示"选中的那天"，
 * 所以这里按 UTC 还原成 LocalDate，不能用本地时区，否则东八区会差一天。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onConfirm(
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                        )
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    ) {
        DatePicker(state = state)
    }
}

/** 24 小时时刻。切换时、分只改变刻度范围，保留另一部分。 */
@Composable
fun AppTimePickerDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
    title: String = stringResource(R.string.action_pick_time),
    dateActions: (@Composable () -> Unit)? = null,
) {
    var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
    var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
    var hours by rememberSaveable { mutableStateOf(true) }
    val hourLabel = stringResource(R.string.ruler_hours)
    val minuteLabel = stringResource(R.string.ruler_minutes)
    TimeRulerSheet(
        title = title,
        display = "%02d:%02d".format(hour, minute),
        onDismiss = onDismiss,
        onConfirm = { onConfirm(LocalTime.of(hour, minute)) },
        header = {
            RulerChip(hourLabel, hours) { hours = true }
            Spacer(Modifier.width(5.dp))
            RulerChip(minuteLabel, !hours) { hours = false }
        },
    ) {
        if (hours) {
            TimeScale(hour, 0..23, hourLabel, cyclic = true) { hour = it }
        } else {
            TimeScale(minute, 0..59, minuteLabel, cyclic = true) { minute = it }
        }
        dateActions?.invoke()
    }
}

/** 任务可同时选择日期与时间。仅日期截止、清除原计划都不需要先写入临时钟点。 */
@Composable
internal fun TaskTimePickerSheet(
    title: String,
    initialDate: LocalDate,
    initialTime: LocalTime,
    allowDateOnly: Boolean,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)?,
    onConfirm: (LocalDate, LocalTime?) -> Unit,
) {
    var date by rememberSaveable { mutableStateOf(initialDate) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    AppTimePickerDialog(
        title = title, initial = initialTime, onDismiss = onDismiss,
        onConfirm = { onConfirm(date, it) },
        dateActions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RulerChip(date.toString()) { calendar = true }
                if (allowDateOnly) {
                    RulerChip(stringResource(R.string.ruler_date_only)) { onConfirm(date, null) }
                }
                if (onClear != null) RulerChip(stringResource(R.string.action_clear), onClick = onClear)
            }
        },
    )
    if (calendar) {
        AppDatePickerDialog(
            initial = date, onDismiss = { calendar = false },
            onConfirm = { date = it; calendar = false },
        )
    }
}
