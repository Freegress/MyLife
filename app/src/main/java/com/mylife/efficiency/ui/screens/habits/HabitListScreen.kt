package com.mylife.efficiency.ui.screens.habits

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.PlanTabs
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.theme.*
import java.time.Instant
import java.time.LocalDate

/** 日常打卡先展示胶囊列表；打卡记录保留近 30 天的横向补记入口。 */
@Composable
fun HabitListScreen(
    onOpenHabit: (Long) -> Unit,
    onCreateHabit: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HabitListViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val checkIn = rememberHabitCheckIn(viewModel.recorder)

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    HabitListContent(state, onCreateHabit, onOpenHabit, checkIn, modifier)
}

@Composable
internal fun HabitListContent(
    state: HabitListUiState,
    onCreateHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onCheckIn: (Habit, HabitDayCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    var history by rememberSaveable { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item("overview") { HabitOverview(state) }
        when {
            state.loading -> item { LoadingIndicator(label = stringResource(R.string.loading_local_data)) }
            !state.hasHabits -> item { HabitWeek(state, onCreateHabit) }
            else -> {
                item("tabs") {
                    PlanTabs(
                        listOf(stringResource(R.string.habit_list_tab), stringResource(R.string.habit_history_tab)),
                        if (history) 1 else 0,
                    ) { history = it == 1 }
                }
                if (history) {
                    item("week") { HabitHistory(state) }
                    item("records") { HabitStripList(state, onOpenHabit, onCheckIn) }
                } else {
                    items(state.rows, key = { it.habit.id }) { row ->
                        HabitRow(row.habit, row.todayCell, { onOpenHabit(row.habit.id) }, onCheckIn)
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitOverview(state: HabitListUiState) {
    val completed = state.rows.count { it.todayCell.state == HabitDayState.ACHIEVED }
    val target = state.rows.count {
        it.todayCell.state !in listOf(HabitDayState.OFF_PLAN, HabitDayState.FUTURE, HabitDayState.SKIPPED)
    }
    Box(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            .fillMaxWidth().heightIn(max = 296.dp).aspectRatio(1.4f)
            .clip(RoundedCornerShape(30.dp)).background(highlightBrush()),
    ) {
        Image(
            painterResource(R.drawable.habit_run), null,
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomEnd)
                .padding(horizontal = 4.dp).offset(y = (-15).dp),
            contentScale = ContentScale.FillWidth,
        )
        Column(Modifier.padding(start = 18.dp, top = 17.dp)) {
            Text(stringResource(R.string.habit_overview), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(completed.toString(), fontSize = if (completed > 9) 57.sp else 78.sp,
                letterSpacing = (-3).sp, color = Ink, lineHeight = 80.sp)
            Text(stringResource(R.string.habit_target, target), fontSize = 12.sp, color = Ink)
        }
    }
}

@Composable
private fun HabitWeek(state: HabitListUiState, onCreate: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val days = (6L downTo 0L).map { state.today.minusDays(it) }
    val labels = stringArrayResource(R.array.habit_strip_weekdays)
    Column(
        modifier = Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            .background(scheme.surface, RoundedCornerShape(28.dp)).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.habit_week), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(SoftIcons.Calendar, null, Modifier.size(18.dp))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { day ->
                val today = day == state.today
                Column(
                    modifier = Modifier.width(35.dp).background(if (today) Ink else scheme.background, CircleShape)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(labels[day.dayOfWeek.value - 1], fontSize = 11.sp, lineHeight = 16.sp,
                        color = if (today) Paper else scheme.onSurfaceVariant)
                    Text(day.dayOfMonth.toString(), color = if (today) Paper else scheme.onSurface, fontSize = 15.sp)
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.size(5.dp).background(if (today) LocalHighlight.current else scheme.outline, CircleShape))
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(stringResource(R.string.habit_first), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onCreate, modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = scheme.onSurface, contentColor = scheme.surface),
        ) {
            Text(stringResource(R.string.action_create_habit))
            Spacer(Modifier.width(8.dp))
            Icon(SoftIcons.Outward, null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HabitHistory(state: HabitListUiState) {
    val scheme = MaterialTheme.colorScheme
    val days = state.dates.takeLast(7)
    val counts = days.map { day ->
        state.rows.count { row -> row.days.any { it.date == day && it.state == HabitDayState.ACHIEVED } }
    }
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(
        modifier = Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            .background(scheme.surface, RoundedCornerShape(26.dp)).padding(horizontal = 18.dp, vertical = 15.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(SoftIcons.Bolt, null, Modifier.size(20.dp))
            Text(stringResource(R.string.habit_week), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(start = 5.dp))
            Text(stringResource(R.string.habit_week_total, counts.sum()), fontSize = 14.sp)
        }
        Spacer(Modifier.height(11.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { i, day ->
                val count = counts[i]
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(count.toString(), fontSize = 12.sp, lineHeight = 15.sp,
                        color = if (count == 0) scheme.onSurfaceVariant else scheme.onSurface)
                    Box(
                        Modifier.padding(vertical = 6.dp).width(9.dp).height(54.dp)
                            .background(scheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (count > 0) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(count.toFloat() / max)
                                .clip(CircleShape).background(highlightBrush()))
                        }
                    }
                    Text(day.dayOfMonth.toString(), fontSize = 11.sp, lineHeight = 14.sp, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * 名称列 + 横向打卡区。
 *
 * 两栏各自纵向排，但行高统一（[Sizes.habitStripRowHeight]），所以隔行分隔线
 * 能横跨两栏连成一条；横向滚动只发生在右栏，名称列钉在原位不会跟着跑。
 */
@Composable
private fun HabitStripList(
    state: HabitListUiState,
    onOpenHabit: (Long) -> Unit,
    onToggleCell: (Habit, HabitDayCell) -> Unit,
) {
    val horizontalState = rememberScrollState()
    val weekdayLabels = stringArrayResource(R.array.habit_strip_weekdays).toList()
    // 只在第一次布局完成后自动滚一次，用户自己滑过之后就不再抢位置。
    var autoScrolled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(horizontalState.maxValue, state.dates.size) {
        if (!autoScrolled && horizontalState.maxValue > 0) {
            horizontalState.scrollTo(horizontalState.maxValue)
            autoScrolled = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.width(Sizes.habitStripNameWidth)) {
                // 与表头同高，名称列才和格子行逐行对齐。
                Box(
                    Modifier.height(Sizes.habitStripHeaderHeight).padding(start = Spacing.screenHorizontal),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(stringResource(R.string.habit_log), style = MaterialTheme.typography.titleSmall)
                }
                state.rows.forEach { row ->
                    HabitNameCell(
                        name = row.habit.name,
                        color = Color(row.habit.colorArgb),
                        onClick = { onOpenHabit(row.habit.id) },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Spacing.screenHorizontal)
                    .horizontalScroll(horizontalState),
            ) {
                // 横向滚动里宽度没有上界，fillMaxWidth 会失效（分隔线会塌成 0 宽），
                // 所以按"列数 × 格宽 + 间距"显式给整片格子定宽。
                Column(modifier = Modifier.width(stripWidth(state.dates.size))) {
                    HabitDateHeader(
                        dates = state.dates,
                        today = state.today,
                        weekdayLabels = weekdayLabels,
                    )
                    state.rows.forEach { row ->
                        HabitDayRow(row = row, onToggleCell = onToggleCell)
                    }
                }
            }
        }
    }
}

/** 横滑区一整行的宽度：列数 × 格宽 + 列间距。 */
private fun stripWidth(columns: Int): Dp =
    if (columns <= 0) 0.dp else Sizes.habitStripCell * columns + Sizes.habitStripGap * (columns - 1)

/** 左侧名称：定宽、最多两行，点一下进详情。 */
@Composable
private fun HabitNameCell(
    name: String,
    color: Color,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.height(Sizes.habitStripRowHeight)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(onClick = onClick)
                .padding(start = Spacing.screenHorizontal, end = Spacing.sm),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** 表头：上排星期短名、下排日号；今天用主色加粗。 */
@Composable
private fun HabitDateHeader(
    dates: List<LocalDate>,
    today: LocalDate,
    weekdayLabels: List<String>,
) {
    Row(
        modifier = Modifier.height(Sizes.habitStripHeaderHeight),
        horizontalArrangement = Arrangement.spacedBy(Sizes.habitStripGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dates.forEach { date ->
            val isToday = date == today
            val color = if (isToday) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(
                modifier = Modifier.width(Sizes.habitStripCell),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = weekdayLabels[date.dayOfWeek.value - 1],
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    maxLines = 1,
                )
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isToday) FontWeight.Bold else null,
                    color = color,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 一行打卡格：列宽、间距与表头完全一致，才不会错位。 */
@Composable
private fun HabitDayRow(
    row: HabitRowState,
    onToggleCell: (Habit, HabitDayCell) -> Unit,
) {
    Column(modifier = Modifier.height(Sizes.habitStripRowHeight)) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Sizes.habitStripGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            row.days.forEach { cell ->
                HabitDayCellBox(
                    habit = row.habit,
                    cell = cell,
                    onClick = { onToggleCell(row.habit, cell) },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * 一个日期格。
 *
 * 已打卡 = 习惯色实心 + 对勾；今天没打卡 = 描一圈习惯色（最显眼的那一格）；
 * 没打卡的过去日只画一小段横线，不用红叉（避免整页看起来像失败记录）；
 * 非计划日在极淡底上点一个小点，且不可点。
 */
@Composable
private fun HabitDayCellBox(
    habit: Habit,
    cell: HabitDayCell,
    onClick: () -> Unit,
) {
    val habitColor = LocalHighlight.current
    val shape = CircleShape
    val achieved = cell.state == HabitDayState.ACHIEVED
    val container = when {
        achieved -> MaterialTheme.colorScheme.onBackground
        cell.isToday -> MaterialTheme.colorScheme.surface
        cell.enabled -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    val dateLabel = stringResource(
        R.string.habit_date_month_day,
        cell.date.monthValue,
        cell.date.dayOfMonth,
    )
    val cellLabel = when {
        achieved -> stringResource(R.string.habit_strip_uncheck_desc, habit.name, dateLabel)
        !cell.enabled -> stringResource(R.string.habit_strip_off_plan_desc, habit.name, dateLabel)
        habit.recordType != HabitRecordType.CHECK ->
            stringResource(R.string.habit_strip_record_desc, habit.name, dateLabel)

        else -> stringResource(R.string.habit_strip_check_desc, habit.name, dateLabel)
    }

    Box(
        modifier = Modifier
            .size(Sizes.habitStripCell)
            .clip(shape)
            .background(container)
            .then(
                if (cell.isToday && !achieved) {
                    Modifier.border(width = 2.dp, color = habitColor, shape = shape)
                } else {
                    Modifier
                },
            )
            .then(if (cell.enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { contentDescription = cellLabel },
        contentAlignment = Alignment.Center,
    ) {
        when {
            achieved -> Icon(
                imageVector = SoftIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(18.dp),
            )

            !cell.enabled -> Box(
                modifier = Modifier
                    .size(Sizes.calendarDot)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )

            else -> Box(
                modifier = Modifier
                    .width(Spacing.md)
                    .height(Spacing.xxs)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HabitStripPreview() {
    EfficiencyTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            val today = LocalDate.of(2026, 10, 30)
            val habit = Habit(
                id = 1L,
                name = "跑步 5 公里",
                description = "",
                recordType = HabitRecordType.CHECK,
                targetValue = 1.0,
                unit = "",
                categoryId = null,
                iconKey = "run",
                colorArgb = 0xFF6FD3B4,
                repeat = Repeat.daily(),
                sortOrder = 0,
                archived = false,
                reminderMinutesOfDay = null,
                createdAt = Instant.now(),
            )
            val checked = HabitRecord(
                id = 0L,
                habitId = habit.id,
                date = today.minusDays(1),
                value = 1.0,
                status = HabitStatus.DONE,
                note = "",
                createdAt = Instant.now(),
                updatedAt = Instant.now(),
            )
            val row = HabitRowState(
                habit = habit,
                days = habit.stripCells(mapOf(checked.date to checked), today),
                todayIndex = HABIT_STRIP_DAYS - 1,
            )
            val weekdayLabels = stringArrayResource(R.array.habit_strip_weekdays).toList()
            val horizontalState = rememberScrollState()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.lg),
            ) {
                Column(modifier = Modifier.width(Sizes.habitStripNameWidth)) {
                    Spacer(modifier = Modifier.height(Sizes.habitStripHeaderHeight))
                    HabitNameCell(name = habit.name, color = Color(habit.colorArgb), onClick = {})
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Spacing.screenHorizontal)
                        .horizontalScroll(horizontalState),
                ) {
                    Column(modifier = Modifier.width(stripWidth(row.days.size))) {
                        HabitDateHeader(
                            dates = row.days.map { it.date },
                            today = today,
                            weekdayLabels = weekdayLabels,
                        )
                        HabitDayRow(row = row, onToggleCell = { _, _ -> })
                    }
                }
            }
        }
    }
}
