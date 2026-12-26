package com.mylife.efficiency.ui.screens.intervals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.reminder.IntervalRules
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.components.AddFab
import com.mylife.efficiency.ui.components.ConfirmDialog
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.MinutePickerSheet
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.AppSemantics
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * 定时提醒列表：每条是一个"每 N 分钟提醒一次"的独立规则。
 *
 * 版式沿用全应用统一的 HabitNow 风格：页内分组标题、44dp 圆角图标块、
 * 半粗标题 + 间隔药丸 + 下一次提醒时间，行尾是启用开关；
 * 新建 / 编辑走页内弹窗（本页没有二级路由，编辑不需要离开列表）。
 */
@Composable
fun IntervalListScreen(
    viewModel: IntervalViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val zone = remember { ZoneId.systemDefault() }
    var editorTarget by remember { mutableStateOf<IntervalEditorTarget?>(null) }
    var pendingDelete by remember { mutableStateOf<IntervalItemUi?>(null) }

    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        IntervalListContent(
            state = state,
            zone = zone,
            onCreate = { editorTarget = IntervalEditorTarget(null) },
            onEdit = { item -> editorTarget = IntervalEditorTarget(item) },
            onToggle = viewModel::setEnabled,
        )

        if (state.items.isNotEmpty()) AddFab(
            onClick = { editorTarget = IntervalEditorTarget(null) },
            contentDescription = stringResource(R.string.interval_new),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.screenHorizontal),
        )
    }

    editorTarget?.let { target ->
        IntervalEditorDialog(
            target = target,
            onDismiss = { editorTarget = null },
            onSave = { draft ->
                viewModel.save(draft)
                editorTarget = null
                val host = snackbarHost
                if (host != null) {
                    scope.launch {
                        host.showMessage(context.getString(R.string.interval_toast_saved, draft.title.trim()))
                    }
                }
            },
            onRequestDelete = { item ->
                editorTarget = null
                pendingDelete = item
            },
        )
    }

    pendingDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.interval_delete_title),
            message = stringResource(R.string.interval_delete_message, item.title),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                viewModel.delete(item.id)
                pendingDelete = null
                val host = snackbarHost
                if (host != null) {
                    scope.launch {
                        host.showMessage(context.getString(R.string.interval_toast_deleted, item.title))
                    }
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** 无状态内容区：便于预览，也把"滚动 + 空态 + 加载"三件事集中在一处。 */
@Composable
private fun IntervalListContent(
    state: IntervalUiState,
    zone: ZoneId,
    onCreate: () -> Unit,
    onEdit: (IntervalItemUi) -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (state.items.isNotEmpty()) SectionHeader(
            title = stringResource(R.string.interval_section_count, state.items.size),
            hint = stringResource(R.string.interval_section_hint),
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> LoadingIndicator()

                state.items.isEmpty() -> EmptyState(
                    icon = SoftIcons.Alarm,
                    title = stringResource(R.string.interval_empty_title),
                    description = stringResource(R.string.interval_empty_desc),
                    actionLabel = stringResource(R.string.interval_empty_action),
                    onActionClick = onCreate,
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Sizes.fabClearance),
                ) {
                    items(items = state.items, key = { it.id }) { item ->
                        IntervalRow(
                            item = item,
                            now = state.now,
                            zone = zone,
                            onClick = { onEdit(item) },
                            onToggle = { enabled -> onToggle(item.id, enabled) },
                        )
                        if (item.id != state.items.last().id) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 单行：图标块 + 标题 + 间隔药丸 + 下次提醒时间 + 启用开关。 */
@Composable
private fun IntervalRow(
    item: IntervalItemUi,
    now: Instant,
    zone: ZoneId,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Sizes.rowIconBox)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SoftIcons.Alarm,
                contentDescription = null,
                modifier = Modifier.size(IntervalGlyphSize),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.md),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (item.enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                IntervalTag(text = intervalLabel(item.intervalMinutes))
                Text(
                    text = if (item.enabled) {
                        nextTriggerLabel(trigger = item.nextTriggerAt, now = now, zone = zone)
                    } else {
                        stringResource(R.string.interval_disabled)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Switch(
            checked = item.enabled,
            onCheckedChange = onToggle,
        )
    }
}

/** 间隔药丸（HabitNow 的小标签样式），高度固定，文字 10sp。 */
@Composable
private fun IntervalTag(text: String) {
    Box(
        modifier = Modifier
            .height(Sizes.tagHeight)
            .background(
                color = AppSemantics.colors.habitTagContainer,
                shape = MaterialTheme.shapes.extraSmall,
            )
            .padding(horizontal = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = AppSemantics.colors.habitTag,
        )
    }
}

/** 编辑目标：item 为空即新建。 */
private data class IntervalEditorTarget(val item: IntervalItemUi?)

@Composable
private fun IntervalEditorDialog(
    target: IntervalEditorTarget,
    onDismiss: () -> Unit,
    onSave: (IntervalDraft) -> Unit,
    onRequestDelete: (IntervalItemUi) -> Unit,
) {
    val item = target.item
    var title by remember(target) { mutableStateOf(item?.title.orEmpty()) }
    var note by remember(target) { mutableStateOf(item?.note.orEmpty()) }
    var currentMinutes by remember(target) { mutableStateOf(item?.intervalMinutes) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var error by remember(target) { mutableStateOf<EditorError?>(null) }

    if (editing) {
        MinutePickerSheet(
            title = stringResource(R.string.interval_field_interval),
            initial = currentMinutes ?: 30,
            limits = IntervalRules.MIN_INTERVAL_MINUTES..IntervalRules.MAX_INTERVAL_MINUTES,
            presets = IntervalPresets,
            onDismiss = { editing = false },
            onConfirm = {
                currentMinutes = it
                if (error != EditorError.TITLE) error = null
                editing = false
            },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (item == null) R.string.interval_new else R.string.interval_edit,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (error == EditorError.TITLE) error = null
                    },
                    label = { Text(stringResource(R.string.interval_field_title)) },
                    isError = error == EditorError.TITLE,
                    supportingText = if (error == EditorError.TITLE) {
                        { Text(stringResource(R.string.interval_error_title)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.interval_field_note)) },
                    modifier = Modifier.padding(top = Spacing.md),
                    minLines = 1,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.large,
                )

                Text(
                    text = stringResource(R.string.interval_field_interval),
                    modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xs),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(currentMinutes?.let { intervalLabel(it) } ?: stringResource(R.string.ruler_time))
                }
                val hintError = error
                if (hintError != null) {
                    Text(
                        text = stringResource(hintError.messageRes),
                        modifier = Modifier.padding(top = Spacing.xs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.interval_section_hint),
                        modifier = Modifier.padding(top = Spacing.xs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (item != null) {
                    TextButton(
                        onClick = { onRequestDelete(item) },
                        modifier = Modifier.padding(top = Spacing.sm),
                    ) {
                        Icon(
                            imageVector = SoftIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.infoHintIcon),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.action_delete),
                            modifier = Modifier.padding(start = Spacing.xxs),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = title.trim()
                    val minutes = currentMinutes
                    when {
                        trimmed.isEmpty() -> error = EditorError.TITLE
                        minutes == null -> error = EditorError.NUMBER
                        !IntervalDisplay.isWithinRange(minutes) -> error = EditorError.RANGE
                        else -> onSave(
                            IntervalDraft(
                                id = item?.id ?: 0L,
                                title = trimmed,
                                note = note,
                                intervalMinutes = minutes,
                                enabled = item?.enabled ?: true,
                            ),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

private enum class EditorError(val messageRes: Int) {
    TITLE(R.string.interval_error_title),
    NUMBER(R.string.interval_error_number),
    RANGE(R.string.interval_error_range),
}

/** 列表与药丸里的间隔说法。 */
@Composable
private fun intervalLabel(minutes: Int): String = when (val label = IntervalDisplay.labelOf(minutes)) {
    is IntervalLabel.Minutes -> stringResource(R.string.interval_every_minutes, label.value)
    is IntervalLabel.Hours -> stringResource(R.string.interval_every_hours, label.value)
    IntervalLabel.Day -> stringResource(R.string.interval_every_day)
}

/** 下一次提醒：今天 / 明天 / 更远的日子，都带具体时刻。 */
@Composable
private fun nextTriggerLabel(trigger: Instant, now: Instant, zone: ZoneId): String {
    val date = trigger.atZone(zone).toLocalDate()
    val today = now.atZone(zone).toLocalDate()
    val time = DateTimeFormat.timeOf(trigger, zone)
    return when (date) {
        today -> stringResource(R.string.interval_next_today, time)
        today.plusDays(1) -> stringResource(R.string.interval_next_tomorrow, time)
        else -> stringResource(R.string.interval_next_later, DateTimeFormat.monthDayOf(date), time)
    }
}

/** 间隔药丸指示图标的边长（Dimens 暂无 24dp 刻度，Material 默认图标即 24dp）。 */
private val IntervalGlyphSize: Dp = 24.dp

private val IntervalPresets: List<Int> = listOf(15, 30, 60, 120, 240, 480, 720, 1_440)

@Preview(showBackground = true, widthDp = 393, heightDp = 823)
@Composable
private fun IntervalListPreview() {
    val now = Instant.parse("2026-10-30T02:00:00Z")
    val sample = listOf(
        IntervalItemUi(
            id = 1,
            title = "喝水",
            note = "",
            intervalMinutes = 45,
            enabled = true,
            nextTriggerAt = now.plusSeconds(45L * 60L),
        ),
        IntervalItemUi(
            id = 2,
            title = "起身远眺",
            note = "",
            intervalMinutes = 120,
            enabled = true,
            nextTriggerAt = now.plusSeconds(3600L),
        ),
        IntervalItemUi(
            id = 3,
            title = "眼药水",
            note = "",
            intervalMinutes = IntervalRules.MAX_INTERVAL_MINUTES,
            enabled = false,
            nextTriggerAt = now.plusSeconds(86_400L),
        ),
    )
    EfficiencyTheme(themeMode = ThemeMode.LIGHT) {
        IntervalListContent(
            state = IntervalUiState(items = sample, now = now, loading = false),
            zone = ZoneId.of("Asia/Shanghai"),
            onCreate = {},
            onEdit = {},
            onToggle = { _, _ -> },
        )
    }
}
