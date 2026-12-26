package com.mylife.efficiency.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.RepeatKind
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AddFab
import com.mylife.efficiency.ui.theme.AppSemantics
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Ink
import com.mylife.efficiency.ui.theme.LocalHighlight
import com.mylife.efficiency.ui.theme.Paper
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * 日历页：系统日历（ColorOS，cal-01.png）形态。
 *
 * 三段结构：顶部周导航 → 日期条 → 视图主体（周＝二维表格 / 日＝时间轴 / 月＝月格）。
 *
 * 周视图是一张真正的二维表：横线按小时、竖线按天、事件块绝对定位在所属日列里，
 * 排布对齐 ColorOS 系统日历——用户明确要求过"周视图要有二维实体表格"，
 * 上一轮那版按天分组的列表因此作废。每列不到 50dp，块内只放时间和标题，
 * 详细信息进编辑页看。
 *
 * 时间口径全部由 [CalendarModels] 的纯函数给出（buildDayLayout / columnSlots /
 * nowOffsetMinutes / defaultEventStart），页面只负责把算好的结果画到屏幕上。
 */

/**
 * 日期行里今日/选中圆的直径。
 * 36dp 是 Dimens.kt 里的 [Sizes.calendarDayCircle]（阶段 8 为日历页新增的 token）。
 */
private val dayCircleSize: Dp = Sizes.calendarDayCircle

/**
 * 选中日（非今天）的描边粗细，统一走 `Sizes.calendarRingWidth`（1.5dp）。
 */
private val selectedDayRing: Dp = Sizes.calendarRingWidth

/** 当前时间气泡高度：24dp 正好容纳 10sp 的“11:11”且不压到相邻整点线。 */
private val nowBubbleHeight: Dp = Spacing.xl

/*
 * 设计稿里三个非 4dp 倍数、Dimens.kt 又还没有对应刻度的量。
 * 先落成具名私有常量（不是散落的魔法数字），等 Lead 决定要不要上提成 Sizes token：
 * `eventAccentWidth`(3dp) 事件块左侧实色竖条、`nowBubbleRadius`(6dp) 时间气泡圆角、
 * `allDayRowHeight`(28dp) 全天行整行高度。
 */
private val eventAccentWidth: Dp = 3.dp
private val nowBubbleRadius: Dp = 6.dp
private val allDayRowHeight: Dp = 28.dp

/** 事件块底色 = 强调色 18% 透明版（设计稿口径），深色主题下也压得住正文对比度。 */
private const val eventContainerFill: Float = 0.18f

/** 周视图固定 7 列。网格的竖线、表头、全天行都按这个数切分，改一处就全对齐。 */
private const val CALENDAR_WEEK_DAYS = 7

/**
 * 日历页入口。函数签名由 `ui/navigation/EfficiencyNavHost.kt` 固定，不要改。
 *
 * @param onOpenEvent 点开一条日程（进日程编辑）
 * @param onCreateEvent 点「+」新建日程，参数是默认起点
 * @param onOpenTask 点开一条已排期任务（进任务编辑）
 */
@Composable
fun CalendarScreen(
    onOpenEvent: (Long) -> Unit,
    onCreateEvent: (Instant) -> Unit,
    onOpenTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<CalendarBlock?>(null) }
    val now = rememberCurrentInstant()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    // 任务块直接进任务编辑页，日程块先弹详情——和改造前的分发规则保持一致，
    // 否则用户点同一个格子会得到两种结果。
    val onBlockClick: (CalendarBlock) -> Unit = { block ->
        val taskId = block.taskId
        if (taskId != null) onOpenTask(taskId) else selected = block
    }

    // 周网格的分发比时间轴多一步：日程也直接进编辑页。
    // 周视图一格里只露出时间和标题，看不出地点/重复，进编辑页比先弹详情再点编辑少一次点击。
    val onWeekBlockClick: (CalendarBlock) -> Unit = { block ->
        val taskId = block.taskId
        val eventId = block.eventId
        when {
            taskId != null -> onOpenTask(taskId)
            eventId != null -> onOpenEvent(eventId)
            // 既不是任务也不是日程的块理论上不存在，兜底仍然走详情，避免点了没反应。
            else -> selected = block
        }
    }

    val weekDays = state.weekDays
    // 日期行的小圆点：只要那天有块（含全天）就亮，用的是同一套 buildDayLayout，
    // 保证"有点"和"点进去有东西"永远一致。
    val markedDays = remember(state.blocks, weekDays, state.zone) {
        weekDays.map { day -> !buildDayLayout(state.blocks, day, state.zone).isEmpty }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f)) {
            WeekNavigationBar(
                monthLabel = stringResource(
                    R.string.calendar_month_title,
                    state.anchor.year,
                    state.anchor.monthValue,
                ),
                weekLabel = stringResource(
                    R.string.calendar_week_of,
                    weekOfYear(state.anchor, state.startOfWeek),
                ),
                onPrevious = viewModel::previous,
                onNext = viewModel::next,
                onToday = viewModel::showToday,
            )
            // 周视图的表头直接长在二维网格上：列宽必须和网格共用同一份切分
            // （左边 48dp 时刻列 + 7 个 weight(1f)），各算一次必然错位，所以这里不画日期条。
            if (state.view != CalendarView.WEEK) {
                WeekDateStrip(
                    days = weekDays,
                    anchor = state.anchor,
                    today = state.today,
                    marked = markedDays,
                    onSelect = viewModel::openDay,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            when (state.view) {
                CalendarView.WEEK -> WeekGrid(
                    state = state,
                    now = now,
                    onBlockClick = onWeekBlockClick,
                    // 点表头只换选中、不切视图：跳走会让人失去"这周我在看哪天"的上下文。
                    onSelectDay = viewModel::selectDay,
                    // 点空白格子＝在那天那个时刻新建日程（系统日历的手感）。
                    onCreateAt = { day, minuteOfDay ->
                        onCreateEvent(
                            day.atStartOfDay(state.zone).plusMinutes(minuteOfDay.toLong()).toInstant(),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )

                CalendarView.DAY -> DayTimeline(
                    state = state,
                    now = now,
                    onBlockClick = onBlockClick,
                    modifier = Modifier.weight(1f),
                )

                CalendarView.MONTH -> MonthGrid(
                    state = state,
                    onDayClick = viewModel::openDay,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViewModePill(
                view = state.view,
                onSelect = viewModel::setView,
                modifier = Modifier.weight(1f),
            )
            AddFab(
                onClick = { onCreateEvent(defaultEventStart(state.anchor, now, state.zone)) },
                contentDescription = stringResource(R.string.calendar_new_event),
            )
        }
    }

    val current = selected
    if (current != null) {
        EventDetailDialog(
            block = current,
            zone = state.zone,
            onEdit = {
                selected = null
                current.eventId?.let(onOpenEvent)
            },
            onDismiss = { selected = null },
        )
    }
}

/* ---------------------------------------------------------------- 顶部周导航 */

/**
 * `‹ 2026年10月 第 44 周 … 今天 ›` 一行。
 * 月份给 titleMedium 半粗（视线第一落点），周数降一级做副信息；
 * 右侧留「今天」而不是 ⋮：翻到别的周以后，回到今天是最刚需的动作。
 */
@Composable
private fun WeekNavigationBar(
    monthLabel: String,
    weekLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(Sizes.topBarIcon)) {
            Icon(
                imageVector = SoftIcons.Previous,
                contentDescription = stringResource(R.string.calendar_prev_week),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text = weekLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onToday) {
            Text(
                text = stringResource(R.string.calendar_today),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(Sizes.topBarIcon)) {
            Icon(
                imageVector = SoftIcons.Next,
                contentDescription = stringResource(R.string.calendar_next_week),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/* ---------------------------------------------------------------- 星期 / 日期行 */

@Composable
private fun WeekDateStrip(
    days: List<LocalDate>,
    anchor: LocalDate,
    today: LocalDate,
    marked: List<Boolean>,
    onSelect: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.stripHorizontal, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Sizes.dateChipGap),
    ) {
        days.forEachIndexed { index, day ->
            DateCell(
                day = day,
                isToday = day == today,
                isSelected = day == anchor,
                marked = marked.getOrElse(index) { false },
                onClick = { onSelect(day) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 一格日期：圆角矩形底 + 星期窄名 + 日号 + 事件小圆点。
 *
 * 版式照参考 App 的 Today 日期条（圆角方块、星期在上日号在下），
 * 但保留系统日历"今天=主色实心、选中但非今天=主色描边"的区分：
 * 两个都实心会分不清"今天"和"我在看哪天"。
 */
@Composable
private fun DateCell(
    day: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    marked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val filled = isSelected
    val shape = RoundedCornerShape(Sizes.dateChipRadius)
    val background = if (filled) {
        Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.86f), colors.primary))
    } else {
        Brush.verticalGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
    }
    val weekdayColor = when {
        filled -> colors.onPrimary.copy(alpha = 0.88f)
        isToday -> colors.primary
        else -> colors.onSurfaceVariant
    }
    val numberColor = when {
        filled -> colors.onPrimary
        isToday -> colors.primary
        else -> colors.onSurface
    }
    val ring = if (isToday && !filled) {
        Modifier.border(selectedDayRing, colors.primary, shape)
    } else {
        Modifier
    }
    val dotColor = when {
        !marked -> Color.Transparent
        filled -> colors.onPrimary
        else -> colors.primary
    }
    Column(
        modifier = modifier
            .height(Sizes.dateChipHeight)
            .clip(shape)
            .background(background)
            .then(ring)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = DateTimeFormat.weekShort(day),
            style = MaterialTheme.typography.labelMedium,
            color = weekdayColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(Spacing.xxs))
        Text(
            text = day.dayOfMonth.toString(),
            // titleLarge 是主题里唯一等于设计稿 22sp 的档位，日号必须比正文大一截。
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                lineHeight = 24.sp,
            ),
            color = numberColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(Spacing.xxs))
        Box(
            modifier = Modifier
                .size(Sizes.calendarDot)
                .background(color = dotColor, shape = CircleShape),
        )
    }
}

/* ---------------------------------------------------------------- 周视图（二维表格） */

/**
 * 周视图＝一张真正的二维表：左边时刻列，右边 7 个等宽日列。
 *
 * 三条口径全部来自 [CalendarModels]，页面不自己算时间：
 * - [buildDayLayout] 给每天的全天块、定时块和起止小时；
 * - [columnSlots] 给重叠分槽数（一天一把尺子，上下午两组重叠不会出现两个半宽）；
 * - [nowOffsetMinutes] 给当前时间线的纵向位置。
 *
 * 列宽对齐靠"同一份切分"而不是调数字：表头、全天行、网格三处都是
 * `48dp 时刻列 + 7 × weight(1f)`，没有额外的水平 padding / spacing。
 */
@Composable
private fun WeekGrid(
    state: CalendarUiState,
    now: Instant,
    onBlockClick: (CalendarBlock) -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onCreateAt: (LocalDate, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.weekDays
    val layouts = remember(state.blocks, days, state.zone) {
        days.map { buildDayLayout(state.blocks, it, state.zone) }
    }
    // 7 列必须共用一套横线：各天起止小时可能不同（有天凌晨有日程会提前），取并集才对得齐。
    val startHour = layouts.minOf { it.startHour }
    val hourCount = layouts.maxOf { it.endHour } - startHour
    val hourHeight = Sizes.calendarWeekHourHeight
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val gridDayLineColor = MaterialTheme.colorScheme.outlineVariant
    val zonedNow = now.atZone(state.zone)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    fun scrollToHour(hour: Int) {
        val offset = hourHeight * (hour - startHour).coerceAtLeast(0)
        val px = with(density) { offset.roundToPx() }
        scope.launch { scroll.scrollTo(px) }
    }

    // 滚动定位口径照系统日历：今天落在"当前小时减一"附近（打开就停在 06:00 会看不见
    // 下午的日程），其它天落在该天最早有内容的小时，那天没内容就保持原位（允许"只选不跳"）。
    LaunchedEffect(state.anchor, days.firstOrNull(), startHour) {
        val index = days.indexOf(state.anchor)
        if (index < 0) return@LaunchedEffect
        val hour = if (state.anchor == state.today) {
            zonedNow.hour - 1
        } else {
            firstTimedHour(layouts[index]) ?: return@LaunchedEffect
        }
        scrollToHour(hour)
    }

    val todayIndex = days.indexOf(state.today)
    val nowMinute = if (todayIndex >= 0) {
        nowOffsetMinutes(layouts[todayIndex], state.today, now, state.zone)
    } else {
        null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(Sizes.calendarHourColumn))
            days.forEachIndexed { index, day ->
                WeekHeaderCell(
                    day = day,
                    isToday = day == state.today,
                    isSelected = day == state.anchor,
                    marked = !layouts[index].isEmpty,
                    onClick = { onSelectDay(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // 全天行只在真有全天块时出现：白占 28dp 会把网格往下挤，还让人疑惑这行是什么。
        if (layouts.any { it.allDay.isNotEmpty() }) {
            WeekAllDayRow(days = days, layouts = layouts, onBlockClick = onBlockClick)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().height(hourHeight * hourCount)) {
                    WeekHourAxis(startHour = startHour, hourCount = hourCount)
                    // 网格线画在整片日列区域上：横线按小时、竖线按天，一层 drawBehind 比
                    // 每格套一条 Divider 少几十个布局节点。
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .drawBehind {
                                drawWeekGrid(
                                    hourHeight = hourHeight.toPx(),
                                    hourCount = hourCount,
                                    hourLineColor = gridLineColor,
                                    dayLineColor = gridDayLineColor,
                                )
                            },
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            days.forEachIndexed { index, _ ->
                                WeekDayColumn(
                                    layout = layouts[index],
                                    startHour = startHour,
                                    hourHeight = hourHeight,
                                    zone = state.zone,
                                    onBlockClick = onBlockClick,
                                    onEmptyTap = { minuteOfDay ->
                                        onCreateAt(days[index], minuteOfDay)
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
            }
            if (nowMinute != null) {
                WeekNowIndicator(
                    offsetMinutes = nowMinute - startHour * 60,
                    text = clockText(zonedNow.hour, zonedNow.minute),
                )
            }
        }
    }
}

/**
 * 表头一格：星期窄名 + 日号圆圈 + 事件圆点。
 *
 * 今天＝主色实心 + onPrimary 字；选中但非今天＝主色描边 + 主色字。
 * 两个都实心就分不清"今天"和"我在看哪天"，这是系统日历的固定语汇。
 */
@Composable
private fun WeekHeaderCell(
    day: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    marked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Sizes.dateChipRadius))
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = weekdayName(day.dayOfWeek),
            style = MaterialTheme.typography.labelMedium,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(Spacing.xs))
        Box(
            modifier = Modifier
                .size(dayCircleSize)
                .clip(CircleShape)
                .background(if (isToday) colors.primary else Color.Transparent)
                .then(
                    if (isSelected && !isToday) {
                        Modifier.border(selectedDayRing, colors.primary, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    isToday -> colors.onPrimary
                    isSelected -> colors.primary
                    else -> colors.onSurface
                },
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Box(
            modifier = Modifier
                .size(Sizes.calendarDot)
                .background(
                    color = if (marked) colors.primary else Color.Transparent,
                    shape = CircleShape,
                ),
        )
    }
}

/**
 * 左侧时刻列：整点标签**竖着居中压在**小时横线上（不是贴在格子里），
 * 扫一眼就知道这条线是几点，和系统日历一致。
 */
@Composable
private fun WeekHourAxis(startHour: Int, hourCount: Int) {
    val hourHeight = Sizes.calendarWeekHourHeight
    Box(
        modifier = Modifier
            .width(Sizes.calendarHourColumn)
            .height(hourHeight * hourCount),
    ) {
        // 第 0 条线在网格最顶端，文案会被裁一半，所以从 1 开始标：07:00 … 24:00。
        for (index in 1..hourCount) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(hourHeight)
                    .offset(y = hourHeight * index - hourHeight / 2),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = hourLabel(startHour + index),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(end = Spacing.xs),
                )
            }
        }
    }
}

/**
 * 全天行：左端「全天」，右端 7 列各自摆胶囊，列宽与网格同一份切分。
 * 只有本周存在全天块时才会被调用（由 [WeekGrid] 判断），所以这里不再做空态。
 */
@Composable
private fun WeekAllDayRow(
    days: List<LocalDate>,
    layouts: List<DayLayout>,
    onBlockClick: (CalendarBlock) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(allDayRowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(Sizes.calendarHourColumn),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = stringResource(R.string.calendar_all_day),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(end = Spacing.xs),
            )
        }
        days.forEachIndexed { index, _ ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                layouts[index].allDay.forEach { block ->
                    WeekAllDayChip(
                        block = block,
                        onClick = { onBlockClick(block) },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

/** 全天胶囊：和网格里的定时块同一套配色（强调色 18% 底 + 强调色字），只是更矮。 */
@Composable
private fun WeekAllDayChip(
    block: CalendarBlock,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (block.isTask) AppSemantics.colors.taskTag else MaterialTheme.colorScheme.primary
    Text(
        text = block.title,
        style = MaterialTheme.typography.labelSmall,
        color = accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(Spacing.xs))
            .background(accent.copy(alpha = eventContainerFill))
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
    )
}

/**
 * 一个日列：把当天的定时块换算成绝对位置摆进格子里。
 *
 * 列宽尺子由 [columnSlots] 给出（当天最大重叠数），和日视图同一口径：
 * 每个重叠簇各自算宽度会让同一列里上下午两组的块边缘左右错位。
 */
@Composable
private fun WeekDayColumn(
    layout: DayLayout,
    startHour: Int,
    hourHeight: Dp,
    zone: ZoneId,
    onBlockClick: (CalendarBlock) -> Unit,
    onEmptyTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hourHeightPx = with(LocalDensity.current) { hourHeight.toPx() }
    BoxWithConstraints(
        modifier = modifier.pointerInput(startHour, hourHeightPx) {
            // 点空白＝新建：30 分钟一格，和系统日历的手感一致。
            // 事件块自己带 clickable，点在块上由子节点消费，不会误触新建。
            detectTapGestures { offset ->
                val minutes = (offset.y / hourHeightPx * 60f).toInt()
                val minuteOfDay = ((startHour * 60 + minutes) / 30) * 30
                onEmptyTap(minuteOfDay.coerceIn(0, 24 * 60 - 30))
            }
        },
    ) {
        val slots = columnSlots(layout.timed)
        val slotWidth = maxWidth / slots
        layout.timed.forEach { timed ->
            WeekEventBlock(
                block = timed.block,
                zone = zone,
                onClick = { onBlockClick(timed.block) },
                modifier = Modifier
                    .offset(
                        x = slotWidth * timed.column,
                        y = weekMinutesToDp(timed.startMinute - startHour * 60),
                    )
                    .width(slotWidth)
                    .height(weekMinutesToDp(timed.endMinute - timed.startMinute))
                    .padding(horizontal = Spacing.xxs, vertical = Spacing.xxs),
            )
        }
    }
}

/**
 * 网格里的事件块：强调色 18% 底 + 左侧 3dp 实色竖条 + 时间/标题两行。
 *
 * 不满一格时只留标题——一格 44dp 塞两行会把标题挤没，而"这是什么事"比
 * "几点到几点"更值得先看到（时间在纵轴上已经能看出来了）。
 */
@Composable
private fun WeekEventBlock(
    block: CalendarBlock,
    zone: ZoneId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 任务用任务标签色、日程用主色：和日视图块、月视图色点是同一套语义。
    val accent = if (block.isTask) AppSemantics.colors.taskTag else MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(Sizes.calendarEventRadius))
            .background(accent.copy(alpha = eventContainerFill))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(eventAccentWidth)
                .background(accent),
        )
        val compact = maxHeight < Sizes.calendarWeekHourHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = eventAccentWidth + Spacing.xxs, end = Spacing.xxs, top = Spacing.xxs),
        ) {
            if (!compact) {
                Text(
                    text = blockTimeLabel(block, zone),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = block.title,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 当前时间线：2dp 主色横线横穿 7 列 + 左端时间气泡（气泡骑在线上，线从中间穿出）。 */
@Composable
private fun WeekNowIndicator(offsetMinutes: Int, text: String) {
    val y = weekMinutesToDp(offsetMinutes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = y - nowBubbleHeight / 2)
            .height(nowBubbleHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(Sizes.calendarHourColumn),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .background(
                        color = LocalHighlight.current,
                        shape = RoundedCornerShape(nowBubbleRadius),
                    )
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(Spacing.xxs)
                .background(LocalHighlight.current),
        )
    }
}

/**
 * 网格线：横线按小时贯穿 7 列，竖线按天分隔。
 *
 * 线宽用 [Dp.Hairline]（最细的物理线）——Dimens.kt 没有 1px 刻度，
 * 而 2dp 的 `Spacing.xxs` 在这么密的网格里会糊成桌布。
 */
private fun DrawScope.drawWeekGrid(
    hourHeight: Float,
    hourCount: Int,
    hourLineColor: Color,
    dayLineColor: Color,
) {
    val stroke = Dp.Hairline.toPx()
    val dayWidth = size.width / CALENDAR_WEEK_DAYS
    for (hour in 0..hourCount) {
        val y = (hourHeight * hour).coerceAtMost(size.height)
        drawLine(hourLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
    }
    // 竖线比横线实一档：深色主题下 outlineVariant 本身就很暗，
    // 再乘同一个 alpha 会整片消失，"二维表格"就只剩一排横线了。
    for (day in 1 until CALENDAR_WEEK_DAYS) {
        val x = dayWidth * day
        drawLine(dayLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
    }
}

/** 该天最早一条定时块落在几点；没有定时块返回 null（全天块不参与滚动定位）。 */
private fun firstTimedHour(layout: DayLayout): Int? =
    layout.timed.minOfOrNull { it.startMinute / 60 }

/** 分钟 -> 周视图格高。日视图是 56dp/小时（[minutesToDp]），两边刻度不同，不能混用。 */
private fun weekMinutesToDp(minutes: Int): Dp =
    (minutes / 60f * Sizes.calendarWeekHourHeight.value).dp

/* ---------------------------------------------------------------- 日视图 */

@Composable
private fun DayTimeline(
    state: CalendarUiState,
    now: Instant,
    onBlockClick: (CalendarBlock) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = state.day
    val layout = remember(state.blocks, day, state.zone) {
        buildDayLayout(state.blocks, day, state.zone)
    }
    val nowMinute = nowOffsetMinutes(layout, day, now, state.zone)
    val zonedNow = now.atZone(state.zone)

    Column(modifier = modifier.fillMaxSize()) {
        if (layout.allDay.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.calendar_all_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                layout.allDay.forEach { block ->
                    AllDayChip(
                        block = block,
                        onClick = { onBlockClick(block) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        TimelineScaffold(
            startHour = layout.startHour,
            hourCount = layout.hourCount,
            nowMinute = nowMinute,
            nowText = clockText(zonedNow.hour, zonedNow.minute),
            initialScrollHour = if (day == state.today) zonedNow.hour else layout.startHour,
            modifier = Modifier.weight(1f),
        ) {
            DayColumn(
                layout = layout,
                zone = state.zone,
                modifier = Modifier.weight(1f),
                onBlockClick = onBlockClick,
            )
        }
    }
}

/* ---------------------------------------------------------------- 时间轴骨架 */

/**
 * 时间轴外壳：左侧时刻列 + 右侧若干等宽列 + 底部留白。
 *
 * 上下滚动放在这里统一处理：时刻列和所有日期列必须在同一个滚动容器里，
 * 否则滚动时列头会和正文脱节（改造前的 bug-007/bug-009 就是各滚各的）。
 */
@Composable
private fun TimelineScaffold(
    startHour: Int,
    hourCount: Int,
    nowMinute: Int?,
    nowText: String,
    initialScrollHour: Int,
    modifier: Modifier = Modifier,
    columns: @Composable RowScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val hourHeight = Sizes.calendarHourHeight
    val gridHeight = hourHeight * hourCount

    // 进页面先滚到"现在"附近：一打开就落在 06:00 会让当天下午的日程完全看不见。
    LaunchedEffect(initialScrollHour, startHour) {
        val target = with(density) {
            (hourHeight * (initialScrollHour - startHour).coerceAtLeast(0)).roundToPx()
        }
        if (target > 0) scroll.scrollTo(target)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scroll),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().height(gridHeight)) {
                HourAxis(startHour = startHour, hourCount = hourCount)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    content = columns,
                )
            }
            Spacer(Modifier.height(Spacing.md))
        }
        if (nowMinute != null) {
            NowIndicator(offsetMinutes = nowMinute - startHour * 60, text = nowText)
        }
    }
}

/** 左侧时刻列。标签贴在整点线的下方，和右侧横线同一水平基准。 */
@Composable
private fun HourAxis(startHour: Int, hourCount: Int) {
    Column(modifier = Modifier.width(Sizes.calendarHourColumn)) {
        repeat(hourCount) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.calendarHourHeight),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text = hourLabel(startHour + index),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(top = Spacing.xxs, end = Spacing.xxs),
                )
            }
        }
    }
}

/** 每格顶端一条整点横线。竖线不画：7 列等宽时加竖线会和上方日期行错位。 */
@Composable
private fun HourLines(hourCount: Int) {
    Column(modifier = Modifier.fillMaxSize()) {
        repeat(hourCount) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.calendarHourHeight),
            ) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

/** 一天一列：整点线 + 按重叠分列摆好的事件块。 */
@Composable
private fun DayColumn(
    layout: DayLayout,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    onBlockClick: (CalendarBlock) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxHeight()) {
        HourLines(hourCount = layout.hourCount)
        // 一天一把列宽尺子（columnSlots 取当天最大列数），而不是每个重叠簇各自算宽度：
        // 同一列里上下午两组重叠会得到两个不同的"半宽"，块边缘就会左右错位。
        // 空列也要有 1 列宽；columnSlots 已经把空列表兜成 1，不能自己再算。
        val slots = columnSlots(layout.timed)
        layout.timed.forEach { timed ->
            val top = minutesToDp(timed.startMinute - layout.startHour * 60)
            val blockHeight = minutesToDp(timed.endMinute - timed.startMinute)
            val slotWidth = maxWidth / slots
            EventBlock(
                block = timed.block,
                zone = zone,
                modifier = Modifier
                    .offset(x = slotWidth * timed.column, y = top)
                    .width(slotWidth)
                    .height(blockHeight)
                    .padding(end = Spacing.xxs, bottom = Spacing.xxs),
                onClick = { onBlockClick(timed.block) },
            )
        }
    }
}

/**
 * 时间轴上的一个事件块。
 *
 * 底色只取主题容器色（日程 = primaryContainer，任务 = 任务标签色）：
 * 用户自选的 colorArgb 不直接铺底，否则深色主题下正文对比度会失控。
 */
@Composable
private fun EventBlock(
    block: CalendarBlock,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val semantic = AppSemantics.colors
    val colors = MaterialTheme.colorScheme
    val container = if (block.isTask) semantic.taskTagContainer else colors.primaryContainer
    val content = if (block.isTask) semantic.taskTag else colors.onPrimaryContainer
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Sizes.calendarEventRadius))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
    ) {
        Text(
            text = block.title,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = blockTimeLabel(block, zone),
            style = MaterialTheme.typography.labelSmall,
            color = content.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 全天块（日视图条 / 周视图列里共用）。 */
@Composable
private fun AllDayChip(
    block: CalendarBlock,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemantics.colors
    val container = if (block.isTask) semantic.taskTagContainer else MaterialTheme.colorScheme.primaryContainer
    val content = if (block.isTask) semantic.taskTag else MaterialTheme.colorScheme.onPrimaryContainer
    Text(
        text = block.title,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(Spacing.xs))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
    )
}

/**
 * 当前时间线：一条 2dp 主色横线 + 左端时间气泡。
 * 气泡骑在线上（整行高度 = 气泡高，垂直居中对齐），所以线看起来是从气泡中间穿出去的。
 */
@Composable
private fun NowIndicator(offsetMinutes: Int, text: String) {
    val y = minutesToDp(offsetMinutes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = y - nowBubbleHeight / 2)
            .height(nowBubbleHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(Sizes.calendarHourColumn),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .background(LocalHighlight.current, RoundedCornerShape(Spacing.xs))
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(Spacing.xxs)
                .background(LocalHighlight.current),
        )
    }
}

/* ---------------------------------------------------------------- 月视图 */

/**
 * 月视图保留"一屏看整月"的能力：周视图负责排布，月视图负责扫读。
 * 点某一天走 [CalendarUiState] 之外的 openDay 回调，由 ViewModel 切到日视图。
 */
@Composable
private fun MonthGrid(
    state: CalendarUiState,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cells = state.monthCells
    // 42 个格子每格都算一次布局太贵，集中在一次 remember 里算好再按下标取。
    val summaries = remember(state.blocks, cells, state.zone) {
        cells.map { day ->
            if (day == null) MonthCellBlocks() else monthCellBlocks(state.blocks, day, state.zone)
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            state.weekHeader.forEach { dayOfWeek ->
                Text(
                    text = weekdayName(dayOfWeek),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = Spacing.xs),
                )
            }
        }
        cells.chunked(7).forEachIndexed { weekIndex, week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEachIndexed { columnIndex, day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        MonthCell(
                            day = day,
                            isToday = day == state.today,
                            isSelected = day == state.anchor,
                            summary = summaries[weekIndex * 7 + columnIndex],
                            onClick = { onDayClick(day) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.md))
        Text(
            text = stringResource(R.string.calendar_month_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )
        Spacer(Modifier.height(Spacing.lg))
    }
}

@Composable
private fun MonthCell(
    day: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    summary: MonthCellBlocks,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ring = if (isSelected && !isToday) {
        Modifier.border(selectedDayRing, colors.primary, CircleShape)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .height(Sizes.calendarMonthCell)
            .clickable(onClick = onClick)
            .padding(Spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(dayCircleSize)
                .background(color = if (isToday) colors.primary else Color.Transparent, shape = CircleShape)
                .then(ring),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isToday -> colors.onPrimary
                    isSelected -> colors.primary
                    else -> colors.onSurface
                },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (summary.total > 0) {
                Box(
                    modifier = Modifier
                        .size(Sizes.calendarDot)
                        .background(colors.primary, CircleShape),
                )
                if (summary.more > 0) {
                    Text(
                        text = "+${summary.more}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- 底部视图切换 */

/**
 * 底部居中药丸：日 / 周 / 月。
 *
 * 参考 App 那颗药丸是「日历 / 待办」的模块切换，但本项目"待办"是底部栏 tab，
 * 这里不能造死链，所以改成同一位置的三视图切换——保留原来 chips 行的能力，
 * 但把入口挪到拇指区，把顶部空间让给周导航。
 */
@Composable
private fun ViewModePill(
    view: CalendarView,
    onSelect: (CalendarView) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .background(Ink, CircleShape)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CalendarView.entries.forEach { option ->
            val isSelected = option == view
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .weight(1f)
                    .background(if (isSelected) Paper else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = Spacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(option.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) Ink else Paper,
                )
            }
        }
    }
}

/* ---------------------------------------------------------------- 详情弹窗 */

@Composable
private fun EventDetailDialog(
    block: CalendarBlock,
    zone: ZoneId,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(block.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                DetailLine(
                    label = stringResource(R.string.calendar_field_time),
                    value = blockDetailTime(block, zone),
                )
                if (block.location.isNotBlank()) {
                    DetailLine(
                        label = stringResource(R.string.calendar_field_location),
                        value = block.location,
                    )
                }
                DetailLine(
                    label = stringResource(R.string.calendar_field_repeat),
                    value = stringResource(repeatLabelRes(block)),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) { Text(stringResource(R.string.action_edit)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(Sizes.calendarHourColumn * 2),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

/* ---------------------------------------------------------------- 小工具 */

/** 每 30 秒刷一次"现在"，当前时间线不需要秒级精度。 */
@Composable
private fun rememberCurrentInstant(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(30_000)
        }
    }
    return now
}

/** 分钟数 -> 时间轴上的 dp 高度。所有纵向定位都走这里，避免到处写 `/ 60f * ...`。 */
private fun minutesToDp(minutes: Int): Dp =
    (minutes / 60f * Sizes.calendarHourHeight.value).dp

private fun clockText(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

/** 周序号按设置里的周起始日算，最小天数取 4（ISO 口径），和系统日历的"第 N 周"对得上。 */
private fun weekOfYear(anchor: LocalDate, startOfWeek: DayOfWeek): Int =
    WeekFields.of(startOfWeek, 4).weekOfWeekBasedYear().getFrom(anchor).toInt()

@Composable
private fun weekdayName(dayOfWeek: DayOfWeek): String =
    stringArrayResource(R.array.calendar_weekday_narrow)[dayOfWeek.value - 1]

private fun CalendarView.labelRes(): Int = when (this) {
    CalendarView.DAY -> R.string.calendar_view_day
    CalendarView.WEEK -> R.string.calendar_view_week
    CalendarView.MONTH -> R.string.calendar_view_month
}

private fun repeatLabelRes(block: CalendarBlock): Int = when (block.repeat.kind) {
    RepeatKind.NONE -> R.string.calendar_repeat_none
    RepeatKind.DAILY -> R.string.calendar_repeat_daily
    RepeatKind.WEEKLY -> R.string.calendar_repeat_weekly
}

/** 事件块里的紧凑时刻：周视图列很窄，跨天只补"次日"不再写日期。 */
@Composable
private fun blockTimeLabel(block: CalendarBlock, zone: ZoneId): String {
    val start = block.startAt.atZone(zone)
    val end = block.endAt.atZone(zone)
    val startText = clockText(start.hour, start.minute)
    val endText = clockText(end.hour, end.minute)
    return if (start.toLocalDate() == end.toLocalDate()) {
        stringResource(R.string.calendar_time_range, startText, endText)
    } else {
        stringResource(R.string.calendar_time_range_next_day, startText, endText)
    }
}

/** 详情里的完整时间：跨天要写清落到哪一天，否则 22:00→02:00 看起来像倒流。 */
@Composable
private fun blockDetailTime(block: CalendarBlock, zone: ZoneId): String {
    val start = block.startAt.atZone(zone)
    val end = block.endAt.atZone(zone)
    if (block.allDay) {
        return stringResource(R.string.calendar_date_all_day, start.monthValue, start.dayOfMonth)
    }
    val startText = clockText(start.hour, start.minute)
    val endText = clockText(end.hour, end.minute)
    return if (start.toLocalDate() == end.toLocalDate()) {
        stringResource(
            R.string.calendar_date_time_range,
            start.monthValue,
            start.dayOfMonth,
            startText,
            endText,
        )
    } else {
        stringResource(
            R.string.calendar_date_time_range_next_day,
            start.monthValue,
            start.dayOfMonth,
            startText,
            end.monthValue,
            end.dayOfMonth,
            endText,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    EfficiencyTheme {
        CalendarScreen(onOpenEvent = {}, onCreateEvent = {}, onOpenTask = {})
    }
}
