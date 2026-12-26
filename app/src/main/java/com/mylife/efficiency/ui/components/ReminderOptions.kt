package com.mylife.efficiency.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mylife.efficiency.R

@Composable
internal fun reminderLabel(offset: Int?): String = when (offset) {
    null -> stringResource(R.string.reminder_none)
    0 -> stringResource(R.string.reminder_on_time)
    else -> stringResource(R.string.reminder_minutes_before, offset)
}

@Composable
internal fun ReminderOffsetSheet(
    offset: Int?,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.ruler_reminder),
    onSelect: (Int?) -> Unit,
) {
    MinutePickerSheet(
        title = title,
        initial = offset ?: 10,
        limits = 0..maxOf(1440, offset ?: 0),
        presets = listOf(0, 10, 30, 60),
        clearLabel = stringResource(R.string.reminder_none),
        onClear = { onSelect(null) },
        onDismiss = onDismiss,
        onConfirm = { onSelect(it) },
    )
}
