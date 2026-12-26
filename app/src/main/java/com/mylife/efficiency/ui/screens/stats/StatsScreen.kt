package com.mylife.efficiency.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.screens.goals.GoalHealthBadge
import com.mylife.efficiency.ui.screens.goals.formatGoalValue
import com.mylife.efficiency.ui.screens.goals.goalUnitLabel
import com.mylife.efficiency.ui.theme.*
import com.mylife.efficiency.ui.util.DateTimeFormat

/**
 * 统计页：先给区间，再给"这些数字怎么来的"。
 *
 * 三条原则：
 * 1. 分母为 0 时不给 0%，直接说"没有数据"；
 * 2. 每个区块都带一句口径说明，数字要能手工对上；
 * 3. 不画趋势线——阶段 6 不伪造趋势（要画就得先有可靠的历史聚合）。
 */
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingIndicator(label = stringResource(R.string.loading_local_data))

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenHorizontal),
            ) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(
                    Modifier.fillMaxWidth().height(50.dp).background(Ink, CircleShape).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatsRange.entries.forEach { range ->
                        val selected = state.range == range
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                                .background(if (selected) Paper else Color.Transparent)
                                .clickable { viewModel.setRange(range) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(range.labelRes()), color = if (selected) Ink else Paper,
                                fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.sm))
                PeriodBar(
                    title = periodTitle(state),
                    onPrevious = viewModel::previous,
                    onNext = viewModel::next,
                    onToday = viewModel::showToday,
                )

                StatsOverview(state)
                SectionHeader(
                    title = stringResource(R.string.stats_section_tasks),
                    hint = sectionHint(
                        caliber = stringResource(R.string.stats_caliber_task),
                        empty = if (state.hasTaskData) {
                            null
                        } else {
                            stringResource(R.string.stats_task_none)
                        },
                    ),
                )
                StatsRow(
                    primary = stringResource(R.string.stats_task_done, state.taskDone, state.taskTotal),
                )

                SectionHeader(
                    title = stringResource(R.string.stats_section_focus),
                    hint = sectionHint(
                        caliber = stringResource(R.string.stats_caliber_focus),
                        empty = if (state.hasFocusData) {
                            null
                        } else {
                            stringResource(R.string.stats_focus_none)
                        },
                    ),
                )
                if (!state.hasFocusData) HintText(stringResource(R.string.stats_focus_none))
                if (state.hasFocusData) {
                    StatsRow(
                        primary = stringResource(
                            R.string.stats_focus_total,
                            formatSeconds(state.focusSeconds).orEmpty(),
                        ),
                    )
                    state.focusShares.forEach { share ->
                        ShareRow(
                            label = categoryLabel(state.categories, share.categoryId),
                            valueLabel = formatSeconds(share.seconds).orEmpty(),
                            ratio = if (state.focusSeconds == 0L) {
                                0f
                            } else {
                                share.seconds.toFloat() / state.focusSeconds
                            },
                        )
                    }
                }

                SectionHeader(
                    title = stringResource(R.string.stats_section_planned),
                    hint = sectionHint(
                        caliber = stringResource(R.string.stats_caliber_planned),
                        empty = if (state.hasPlannedData) {
                            null
                        } else {
                            stringResource(R.string.stats_planned_none)
                        },
                    ),
                )
                if (!state.hasPlannedData) HintText(stringResource(R.string.stats_planned_none))
                if (state.hasPlannedData) {
                    StatsRow(
                        primary = stringResource(
                            R.string.stats_planned_total,
                            formatMinutes(state.plannedMinutes).orEmpty(),
                        ),
                    )
                    state.plannedShares.forEach { share ->
                        ShareRow(
                            label = categoryLabel(state.categories, share.categoryId),
                            valueLabel = formatMinutes(share.minutes).orEmpty(),
                            ratio = if (state.plannedMinutes == 0) {
                                0f
                            } else {
                                share.minutes.toFloat() / state.plannedMinutes
                            },
                        )
                    }
                }

                SectionHeader(
                    title = stringResource(R.string.stats_section_habits),
                    hint = sectionHint(
                        caliber = stringResource(R.string.stats_caliber_habit),
                        empty = if (state.hasHabitData) {
                            null
                        } else {
                            stringResource(R.string.stats_habit_none)
                        },
                    ),
                )
                if (!state.hasHabitData) HintText(stringResource(R.string.stats_habit_none))
                if (state.hasHabitData) {
                    StatsRow(
                        primary = stringResource(
                            R.string.stats_habit_detail,
                            state.habitStats.achieved,
                            state.habitStats.planned,
                        ),
                    )
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    // 这一行带具体数字（稳定习惯个数 + 阈值），属于元数据，留在页面上。
                    HintText(
                        stringResource(
                            R.string.stats_habit_stable,
                            state.habitStats.stableCount,
                            (STABLE_HABIT_RATE * 100).toInt(),
                        ),
                    )
                }

                SectionHeader(
                    title = stringResource(R.string.stats_section_goals),
                    hint = sectionHint(
                        caliber = stringResource(R.string.stats_caliber_goals),
                        empty = if (state.hasGoals) null else stringResource(R.string.stats_goals_none),
                    ),
                )
                if (!state.hasGoals) HintText(stringResource(R.string.stats_goals_none))
                if (state.hasGoals) {
                    state.goals.forEach { row ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = Spacing.xs),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.padding(Spacing.md)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = row.goal.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GoalHealthBadge(row.health)
                                }
                                Spacer(modifier = Modifier.height(Spacing.xs))
                                Text(
                                    text = stringResource(
                                        R.string.goal_progress_amount,
                                        formatGoalValue(row.progress.achieved),
                                        formatGoalValue(row.progress.target),
                                        goalUnitLabel(row.goal),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(Spacing.xs))
                                LinearProgressIndicator(
                                    progress = { row.progress.ratio },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xxl))
            }
        }
    }
}

@Composable
private fun StatsOverview(state: StatsUiState) {
    val tasks = percentLabel(state.taskDone, state.taskTotal)
    val habits = percentLabel(state.habitStats.rate, state.hasHabitData)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RateCard(
            label = stringResource(R.string.task_rate_label),
            value = tasks,
            progress = if (state.taskTotal > 0) state.taskDone.toFloat() / state.taskTotal else 0f,
            warm = false, modifier = Modifier.weight(1f),
        )
        RateCard(
            label = stringResource(R.string.habit_rate_label),
            value = habits,
            progress = state.habitStats.rate,
            warm = true, modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RateCard(label: String, value: String?, progress: Float, warm: Boolean, modifier: Modifier) {
    val foreground = if (warm) Ink else Paper
    val brush = if (warm) highlightBrush() else espressoBrush()
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(brush).padding(16.dp),
    ) {
        Text(label, color = foreground, fontSize = 14.sp)
        Text(value ?: "—", modifier = Modifier.padding(vertical = 10.dp),
            color = foreground, fontSize = 35.sp, lineHeight = 42.sp, letterSpacing = (-1).sp, maxLines = 1)
        Box(Modifier.fillMaxWidth().height(4.dp).background(foreground.copy(alpha = 0.24f), CircleShape)) {
            if (value != null) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp)
                    .background(if (warm) Ink else LocalHighlight.current, CircleShape))
            }
        }
    }
}

@Composable
private fun PeriodBar(
    title: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(
                SoftIcons.Previous,
                contentDescription = stringResource(R.string.calendar_previous),
            )
        }
        Text(
            text = title,
            fontSize = 14.sp,
            maxLines = 1,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNext) {
            Icon(
                SoftIcons.Next,
                contentDescription = stringResource(R.string.calendar_next),
            )
        }
        TextButton(onClick = onToday) {
            Text(stringResource(R.string.calendar_today))
        }
    }
}

@Composable
private fun StatsRow(primary: String) {
    Text(
        text = primary,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
    )
}

@Composable
private fun ShareRow(label: String, valueLabel: String, ratio: Float) {
    Column(modifier = Modifier.padding(vertical = Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(Spacing.xxs))
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = Spacing.xs),
    )
}

/**
 * 弹窗正文：口径说明 + （没有数据时）一句"这段为什么是空的"。
 *
 * 这两段原本各占页面上的一行灰字，五个区块叠起来就是十行；收进问号后
 * 页面只剩数字，想对账的人点开还能看全。
 */
private fun sectionHint(caliber: String, empty: String?): String =
    if (empty == null) caliber else empty + "\n\n" + caliber

internal fun StatsRange.labelRes(): Int = when (this) {
    StatsRange.DAY -> R.string.stats_range_day
    StatsRange.WEEK -> R.string.stats_range_week
    StatsRange.MONTH -> R.string.stats_range_month
    StatsRange.CUSTOM -> R.string.stats_range_custom
}

private fun periodTitle(state: StatsUiState): String {
    val window = state.window ?: return ""
    return when (state.range) {
        StatsRange.DAY -> DateTimeFormat.monthDayOf(window.from)
        StatsRange.MONTH -> "%d 年 %d 月".format(window.from.year, window.from.monthValue)
        else -> DateTimeFormat.monthDayOf(window.from) + " - " + DateTimeFormat.monthDayOf(window.to)
    }
}

@Preview(showBackground = true)
@Composable
private fun StatsPreview() {
    EfficiencyTheme { StatsScreen() }
}
