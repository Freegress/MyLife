package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.CategoryAvatar
import com.mylife.efficiency.ui.components.ConfirmDialog
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * 习惯详情：连续天数、完成率、月度热力图、单日补记。
 *
 * 日历里每一天都同时带底色和文字（日期 + 状态符号），
 * 看灰度截图也能分清达标和未达标，不是只靠颜色。
 */
@Composable
fun HabitDetailScreen(
    habitId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HabitDetailViewModel = viewModel(factory = AppViewModelFactory.habitDetail(habitId)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }

    if (state.loading) {
        LoadingIndicator(label = stringResource(R.string.loading_local_data), modifier = modifier)
        return
    }

    val habit = state.habit
    if (habit == null) {
        Column(modifier = modifier.fillMaxSize()) {
            EmptyState(
                icon = SoftIcons.Heart,
                title = stringResource(R.string.habit_not_found_title),
                description = stringResource(R.string.habit_not_found_desc),
                actionLabel = stringResource(R.string.action_back),
                onActionClick = onBack,
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenHorizontal),
    ) {
        Spacer(modifier = Modifier.height(Spacing.sm))

        HabitHeaderCard(habit = habit)

        Spacer(modifier = Modifier.height(Spacing.md))

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatCell(
                label = stringResource(R.string.habit_stat_streak),
                value = stringResource(R.string.habit_stat_days, state.currentStreak),
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = stringResource(R.string.habit_stat_best),
                value = stringResource(R.string.habit_stat_days, state.bestStreak),
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = stringResource(R.string.habit_stat_week),
                value = "${state.weekAchieved}/${state.weekPlanned}",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        StatCell(
            label = stringResource(R.string.habit_stat_month_rate, state.monthAchieved, state.monthPlanned),
            value = "${(state.monthRate * 100).roundToInt()}%",
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(Spacing.lg))

        MonthHeader(
            month = state.month,
            canGoNext = state.month.isBefore(YearMonth.from(state.today)),
            onPrevious = viewModel::showPreviousMonth,
            onNext = viewModel::showNextMonth,
        )

        WeekdayHeader()

        MonthGrid(
            month = state.month,
            today = state.today,
            habit = habit,
            records = state.records,
            onDayClick = { date -> selectedDay = date },
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        CalendarLegend()

        Spacer(modifier = Modifier.height(Spacing.lg))

        Button(
            onClick = { onEdit(habit.id) },
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.buttonHeight),
        ) {
            Text(stringResource(R.string.action_edit))
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(
                onClick = {
                    if (habit.archived) {
                        viewModel.setArchived(false)
                        scope.launch { snackbarHost?.showMessage(context.getString(R.string.habit_toast_unarchived)) }
                    } else {
                        confirmArchive = true
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (habit.archived) R.string.action_unarchive_habit else R.string.action_archive_habit,
                    ),
                )
            }
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xxl))
    }

    selectedDay?.let { date ->
        HabitDayDialog(
            habit = habit,
            date = date,
            record = state.records[date],
            state = habit.dayStateOf(date, state.records[date], state.today),
            onDismiss = { selectedDay = null },
            onToggle = {
                viewModel.toggleDay(date)
                selectedDay = null
            },
            onRecordValue = { value ->
                viewModel.recordValue(date, value)
                selectedDay = null
            },
            onSkip = {
                viewModel.skipDay(date)
                selectedDay = null
            },
            onClear = {
                viewModel.clearDay(date)
                selectedDay = null
            },
        )
    }

    if (confirmArchive) {
        ConfirmDialog(
            title = stringResource(R.string.habit_archive_title),
            message = stringResource(R.string.habit_archive_message, habit.name),
            confirmLabel = stringResource(R.string.action_archive_habit),
            onConfirm = {
                confirmArchive = false
                viewModel.setArchived(true)
                scope.launch { snackbarHost?.showMessage(context.getString(R.string.habit_toast_archived)) }
                onBack()
            },
            onDismiss = { confirmArchive = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.habit_delete_title),
            message = stringResource(R.string.habit_delete_message, habit.name),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.deleteHabit()
                scope.launch { snackbarHost?.showMessage(context.getString(R.string.habit_toast_deleted, habit.name)) }
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun HabitHeaderCard(habit: Habit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryAvatar(
                colorArgb = habit.colorArgb,
                iconKey = habit.iconKey,
                size = 44.dp,
                iconSize = 22.dp,
            )
            Spacer(modifier = Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (habit.description.isNotBlank()) {
                    Text(
                        text = habit.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = habitPlanLabel(habit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "每天 · 8 杯" 这种一句话计划说明。 */
@Composable
private fun habitPlanLabel(habit: Habit): String {
    val repeat = when (habit.repeat.kind) {
        com.mylife.efficiency.domain.model.RepeatKind.WEEKLY -> {
            val labels = stringResource(R.string.habit_weekday_short)
            val days = daysOfMask(habit.repeat.daysMask)
                .sortedBy { it.value }
                .joinToString("") { labels[it.value - 1].toString() }
            stringResource(R.string.habit_repeat_weekly_days, days)
        }
        else -> stringResource(R.string.habit_repeat_daily)
    }
    val target = habit.targetLabel()
    return if (target == null) repeat else "$repeat · $target"
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Text(text = "‹", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            text = stringResource(R.string.habit_month_title, month.year, month.monthValue),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = onNext, enabled = canGoNext) {
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = if (canGoNext) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun WeekdayHeader() {
    val labels = stringResource(R.string.habit_weekday_short)
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEach { ch ->
            Text(
                text = ch.toString(),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 月度网格。7 列铺满宽度，行数按当月天数算，
 * 每格显示日号 + 状态符号（✓ / ● / – / 空），颜色只是第二层信息。
 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    habit: Habit,
    records: Map<LocalDate, com.mylife.efficiency.domain.model.HabitRecord>,
    onDayClick: (LocalDate) -> Unit,
) {
    val firstDay = month.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val cells: List<LocalDate?> = buildList {
        repeat(leadingBlanks) { add(null) }
        for (day in 1..days) add(month.atDay(day))
        while (size % 7 != 0) add(null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f)) {
                        if (date == null) {
                            Spacer(modifier = Modifier.aspectRatio(1f))
                        } else {
                            DayCell(
                                date = date,
                                dayState = habit.dayStateOf(date, records[date], today),
                                isToday = date == today,
                                onClick = { onDayClick(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    dayState: HabitDayState,
    isToday: Boolean,
    onClick: () -> Unit,
) {
    val container = when (dayState) {
        HabitDayState.ACHIEVED -> MaterialTheme.colorScheme.secondaryContainer
        HabitDayState.PARTIAL -> MaterialTheme.colorScheme.tertiaryContainer
        HabitDayState.MISSED -> MaterialTheme.colorScheme.errorContainer
        HabitDayState.SKIPPED -> MaterialTheme.colorScheme.surfaceContainerHigh
        HabitDayState.NOT_RECORDED -> MaterialTheme.colorScheme.surfaceContainer
        HabitDayState.OFF_PLAN, HabitDayState.FUTURE -> MaterialTheme.colorScheme.surface
    }
    val content = when (dayState) {
        HabitDayState.ACHIEVED -> MaterialTheme.colorScheme.onSecondaryContainer
        HabitDayState.PARTIAL -> MaterialTheme.colorScheme.onTertiaryContainer
        HabitDayState.MISSED -> MaterialTheme.colorScheme.onErrorContainer
        HabitDayState.OFF_PLAN, HabitDayState.FUTURE -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val mark = when (dayState) {
        HabitDayState.ACHIEVED -> "✓"
        HabitDayState.PARTIAL, HabitDayState.MISSED -> "●"
        HabitDayState.SKIPPED -> "–"
        else -> ""
    }

    Column(
        modifier = Modifier
            .aspectRatio(1f)
            .background(container, RoundedCornerShape(Spacing.sm))
            .border(
                width = if (isToday) 1.5.dp else 0.dp,
                color = if (isToday) MaterialTheme.colorScheme.primary else container,
                shape = RoundedCornerShape(Spacing.sm),
            )
            .clickable(enabled = dayState != HabitDayState.OFF_PLAN && dayState != HabitDayState.FUTURE, onClick = onClick)
            .padding(Spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = content,
        )
        if (mark.isNotEmpty()) {
            Text(
                text = mark,
                style = MaterialTheme.typography.labelSmall,
                color = content,
            )
        }
    }
}

@Composable
private fun CalendarLegend() {
    val items = listOf(
        R.string.habit_state_achieved,
        R.string.habit_state_partial,
        R.string.habit_state_missed,
        R.string.habit_state_skipped,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        items.forEach { res ->
            Text(
                text = stringResource(res),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 单日详情弹窗：补记、改值、跳过、清除都在这里。
 * 未来日期不允许操作——补记可以回溯，不能预支。
 */
@Composable
private fun HabitDayDialog(
    habit: Habit,
    date: LocalDate,
    record: com.mylife.efficiency.domain.model.HabitRecord?,
    state: HabitDayState,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onRecordValue: (Double) -> Unit,
    onSkip: () -> Unit,
    onClear: () -> Unit,
) {
    if (habit.recordType == HabitRecordType.DURATION && state != HabitDayState.FUTURE) {
        HabitDurationSheet(habit, date, record?.value, onDismiss, onRecordValue, onSkip, onClear)
        return
    }
    var input by remember(date) {
        mutableStateOf(record?.value?.takeIf { it > 0.0 }?.let { formatHabitValue(it) } ?: "")
    }
    val future = state == HabitDayState.FUTURE
    val stateLabel = when (state) {
        HabitDayState.ACHIEVED -> stringResource(R.string.habit_state_achieved)
        HabitDayState.PARTIAL -> stringResource(R.string.habit_state_partial)
        HabitDayState.MISSED -> stringResource(R.string.habit_state_missed)
        HabitDayState.SKIPPED -> stringResource(R.string.habit_state_skipped)
        HabitDayState.NOT_RECORDED -> stringResource(R.string.habit_state_not_recorded)
        HabitDayState.OFF_PLAN -> stringResource(R.string.habit_state_off_plan)
        HabitDayState.FUTURE -> stringResource(R.string.habit_state_not_started)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.habit_day_title, date.monthValue, date.dayOfMonth)) },
        text = {
            Column {
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (future) {
                    Text(
                        text = stringResource(R.string.habit_day_future_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (habit.recordType != HabitRecordType.CHECK) {
                        Spacer(modifier = Modifier.height(Spacing.sm))
                        OutlinedTextField(
                            value = input,
                            onValueChange = { raw ->
                                input = raw.filter { ch -> ch.isDigit() || ch == '.' }.take(8)
                            },
                            label = { Text(stringResource(R.string.habit_field_value)) },
                            supportingText = {
                                Text(stringResource(R.string.habit_value_target, habit.targetLabel() ?: ""))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (habit.recordType == HabitRecordType.CHECK) {
                            TextButton(onClick = onToggle) {
                                Text(
                                    stringResource(
                                        if (state == HabitDayState.ACHIEVED) {
                                            R.string.action_clear_record
                                        } else {
                                            R.string.action_mark_done
                                        },
                                    ),
                                )
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    input.toDoubleOrNull()?.let(onRecordValue)
                                },
                                enabled = input.toDoubleOrNull() != null,
                            ) {
                                Text(stringResource(R.string.action_record))
                            }
                        }
                        TextButton(onClick = onSkip) { Text(stringResource(R.string.action_skip_today)) }
                        if (record != null) {
                            TextButton(onClick = onClear) { Text(stringResource(R.string.action_clear_record)) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}
