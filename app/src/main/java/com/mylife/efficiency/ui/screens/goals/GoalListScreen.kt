package com.mylife.efficiency.ui.screens.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalPeriod
import com.mylife.efficiency.domain.model.GoalProgressSource
import com.mylife.efficiency.domain.model.GoalStatus
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AddFab
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.Instant
import java.time.LocalDate

/**
 * 目标列表：进行中与已结束分开，进度实时算（见 GoalProgress）。
 * 这里不做勾选类操作——目标的推进只由关联数据或手动值决定，不靠列表点一下。
 */
@Composable
fun GoalListScreen(
    onOpenGoal: (Long) -> Unit,
    onCreateGoal: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GoalListViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingIndicator(label = stringResource(R.string.loading_local_data))

            !state.hasGoals -> Column(modifier = Modifier.fillMaxSize()) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                EmptyState(
                    icon = SoftIcons.Star,
                    title = stringResource(R.string.goal_empty_title),
                    description = stringResource(R.string.goal_empty_desc),
                    actionLabel = stringResource(R.string.action_create_goal),
                    onActionClick = onCreateGoal,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Sizes.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.itemGap),
            ) {
                if (state.running.isNotEmpty()) {
                    item(key = "running-header") {
                        SectionHeader(
                            title = stringResource(R.string.goal_section_running),
                            subtitle = stringResource(R.string.goal_running_count, state.runningCount),
                        )
                    }
                    items(state.running, key = { "goal-" + it.goal.id }) { row ->
                        GoalCard(row = row, onClick = { onOpenGoal(row.goal.id) })
                    }
                }
                if (state.finished.isNotEmpty()) {
                    item(key = "finished-header") {
                        SectionHeader(
                            title = stringResource(R.string.goal_section_finished),
                            subtitle = stringResource(R.string.goal_running_count, state.finishedCount),
                        )
                    }
                    items(state.finished, key = { "goal-" + it.goal.id }) { row ->
                        GoalCard(row = row, onClick = { onOpenGoal(row.goal.id) })
                    }
                }
            }
        }

        AddFab(
            onClick = onCreateGoal,
            contentDescription = stringResource(R.string.action_create_goal),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.screenHorizontal),
        )
    }
}

@Composable
private fun GoalCard(row: GoalRowState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                GoalHealthBadge(row.health)
            }
            Spacer(modifier = Modifier.height(Spacing.sm))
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
            Spacer(modifier = Modifier.height(Spacing.sm))
            LinearProgressIndicator(
                progress = { row.progress.ratio },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = stringResource(
                    R.string.goal_window_label,
                    DateTimeFormat.monthDayOf(row.window.from),
                    DateTimeFormat.monthDayOf(row.window.to),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 健康度徽标：图标式颜色 + 文字，避免只靠颜色表达状态。 */
@Composable
internal fun GoalHealthBadge(health: GoalHealth, modifier: Modifier = Modifier) {
    val container = when (health) {
        GoalHealth.ON_TRACK -> MaterialTheme.colorScheme.secondaryContainer
        GoalHealth.DUE_SOON -> MaterialTheme.colorScheme.tertiaryContainer
        GoalHealth.OVERDUE -> MaterialTheme.colorScheme.errorContainer
        GoalHealth.PAUSED,
        GoalHealth.COMPLETED,
        GoalHealth.ARCHIVED,
        -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = when (health) {
        GoalHealth.ON_TRACK -> MaterialTheme.colorScheme.onSecondaryContainer
        GoalHealth.DUE_SOON -> MaterialTheme.colorScheme.onTertiaryContainer
        GoalHealth.OVERDUE -> MaterialTheme.colorScheme.onErrorContainer
        GoalHealth.PAUSED,
        GoalHealth.COMPLETED,
        GoalHealth.ARCHIVED,
        -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = MaterialTheme.shapes.small, color = container, modifier = modifier) {
        Text(
            text = stringResource(health.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
        )
    }
}

internal fun GoalHealth.labelRes(): Int = when (this) {
    GoalHealth.ON_TRACK -> R.string.goal_health_on_track
    GoalHealth.DUE_SOON -> R.string.goal_health_due_soon
    GoalHealth.OVERDUE -> R.string.goal_health_overdue
    GoalHealth.PAUSED -> R.string.goal_health_paused
    GoalHealth.COMPLETED -> R.string.goal_health_completed
    GoalHealth.ARCHIVED -> R.string.goal_health_archived
}

private fun previewGoal(): Goal = Goal(
    id = 1L,
    name = "这周完成 10 个任务",
    source = GoalProgressSource.TASK_COUNT,
    targetValue = 10.0,
    period = GoalPeriod.WEEK,
    startDate = LocalDate.of(2026, 10, 26),
    status = GoalStatus.ACTIVE,
    createdAt = Instant.parse("2026-10-26T00:00:00Z"),
)

@Preview(showBackground = true)
@Composable
private fun GoalCardPreview() {
    EfficiencyTheme {
        GoalCard(
            row = GoalRowState(
                goal = previewGoal(),
                progress = goalProgress(previewGoal(), achieved = 6.0, hasData = true),
                health = GoalHealth.ON_TRACK,
                window = GoalWindow(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1)),
            ),
            onClick = {},
        )
    }
}
