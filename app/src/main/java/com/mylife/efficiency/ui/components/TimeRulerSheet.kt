package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.*

/** 两种面板共用同一套刻度、指针和操作区。草稿在面板内，只有确认才提交。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRulerSheet(
    title: String,
    display: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    valid: Boolean = true,
    header: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        contentColor = RulerLight,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        dragHandle = null,
    ) {
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp)
                .fillMaxWidth().clip(shape)
                .background(Brush.verticalGradient(listOf(RulerTop, RulerSurface, RulerSurface)))
                .border(1.dp, RulerLight.copy(alpha = 0.30f), shape)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.width(34.dp).height(4.dp).background(RulerLight.copy(alpha = 0.28f), CircleShape))
            Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, modifier = Modifier.weight(1f).padding(start = 4.dp),
                    fontWeight = FontWeight.Medium, color = Paper, fontSize = 16.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                header()
            }
            content()
            Row(
                Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    RulerChip(stringResource(R.string.action_cancel), onClick = onDismiss)
                }
                Box(
                    Modifier.size(60.dp).clip(CircleShape)
                        .background(RulerAmber.copy(alpha = if (valid) 0.15f else 0.04f))
                        .clickable(enabled = valid, role = Role.Button, onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(48.dp).background(
                            Brush.verticalGradient(
                                if (valid) listOf(RulerAmber, RulerLight, RulerAmber)
                                else listOf(Color.DarkGray, Color.Gray),
                            ), CircleShape,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SoftIcons.Check, stringResource(R.string.action_confirm), tint = Ink, modifier = Modifier.size(26.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        display, overflow = TextOverflow.Ellipsis,
                        color = RulerAmber, fontWeight = FontWeight.Normal,
                        fontSize = when {
                            display.length > 8 -> 14.sp
                            display.length > 6 -> 18.sp
                            else -> 26.sp
                        },
                        letterSpacing = (-0.5).sp, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RulerChip(text: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp)
            .background(if (active) RulerAmber else Paper.copy(alpha = 0.09f), CircleShape)
            .border(1.dp, RulerLight.copy(alpha = 0.16f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (active) Ink else RulerLight, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1)
    }
}

/** 分钟型时长与提前提醒。保留键盘入口，长时长无需逐格滑动。 */
@Composable
internal fun MinutePickerSheet(
    title: String,
    initial: Int,
    limits: IntRange,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    onClear: (() -> Unit)? = null,
    clearLabel: String = stringResource(R.string.action_clear),
    presets: List<Int> = emptyList(),
    hint: String? = null,
    asTimer: Boolean = false,
) {
    AmountPickerSheet(
        title = title, initial = initial.coerceIn(limits).toString(), limits = limits,
        unit = stringResource(R.string.ruler_minutes), onDismiss = onDismiss,
        onConfirm = { onConfirm(it.toInt()) }, onClear = onClear, clearLabel = clearLabel,
        presets = presets, hint = hint, asTimer = asTimer,
    )
}

@Composable
internal fun AmountPickerSheet(
    title: String,
    initial: String,
    limits: IntRange,
    unit: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onClear: (() -> Unit)? = null,
    clearLabel: String = stringResource(R.string.action_clear),
    presets: List<Int> = emptyList(),
    hint: String? = null,
    asTimer: Boolean = false,
    allowDecimal: Boolean = false,
    extraActions: (@Composable () -> Unit)? = null,
) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val number = draft.toDoubleOrNull()
    val valid = number != null && number <= limits.last &&
        (number >= limits.first || (allowDecimal && limits.first == 1 && number > 0.0))
    val selected = (number?.toInt() ?: limits.first).coerceIn(limits)
    val rangeText = stringResource(R.string.ruler_range, limits.first, limits.last, unit)
    val commit = { if (valid) onConfirm(if (allowDecimal) draft else selected.toString()) }
    val display = when {
        !valid -> "—"
        asTimer -> "%02d:00".format(selected)
        else -> stringResource(R.string.ruler_amount, if (allowDecimal) draft else selected.toString(), unit)
    }
    TimeRulerSheet(
        title = title, display = display,
        onDismiss = onDismiss, onConfirm = commit, valid = valid,
        header = {
            if (onClear != null) {
                TextButton(onClick = onClear) { Text(clearLabel, color = RulerLight) }
            }
            IconButton(onClick = { typing = !typing }) {
                Icon(
                    if (typing) SoftIcons.Ruler else SoftIcons.Keyboard,
                    stringResource(if (typing) R.string.ruler_slide else R.string.ruler_keyboard),
                    tint = RulerLight,
                )
            }
        },
    ) {
        if (hint != null) {
            Text(hint, color = RulerLight.copy(alpha = 0.78f), fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp))
        }
        if (typing) {
            val focus = remember { FocusRequester() }
            OutlinedTextField(
                value = draft,
                onValueChange = { raw ->
                    val normalized = raw.replace(',', '.')
                    if (normalized.length <= 8 && normalized.all { it in '0'..'9' || allowDecimal && it == '.' } &&
                        normalized.count { it == '.' } <= 1) draft = normalized
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(unit) },
                supportingText = { Text(rangeText, color = RulerLight) },
                isError = !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { commit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Paper, unfocusedTextColor = Paper, errorTextColor = Paper,
                    focusedBorderColor = RulerAmber, focusedLabelColor = RulerAmber, cursorColor = RulerAmber,
                    unfocusedLabelColor = RulerLight,
                ),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            TimeScale(selected, limits, unit) { draft = it.toString() }
            if (!valid) Text(rangeText, color = RulerLight, fontSize = 12.sp)
        }
        extraActions?.invoke()
        if (presets.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { n ->
                    RulerChip(if (n == 0) stringResource(R.string.reminder_on_time) else n.toString(), n == selected) {
                        draft = n.toString()
                    }
                }
            }
        }
    }
}
