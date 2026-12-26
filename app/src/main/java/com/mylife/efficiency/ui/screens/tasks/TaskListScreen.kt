package com.mylife.efficiency.ui.screens.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.TaskRow
import com.mylife.efficiency.ui.components.PlanTabs
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.launch

@Composable
fun TaskListScreen(
    onCreateTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskListViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // 同一时刻只允许一行滑开：这里存"当前滑开的行 id"，别的行读到 id 不是自己就收回去。
    // 不用 rememberSaveable：这是"一口气"的交互中间态，进程重建后没有恢复的意义。
    var openRowId by remember { mutableStateOf<String?>(null) }
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // 滑开后点删除区才走到这里：先写库，再给一句"删了哪条"的提示——
    // 行是滑出来的、点一下就没了，不给提示用户会怀疑自己删错了对象。
    val deleteTask: (Task) -> Unit = { task ->
        viewModel.delete(task)
        val host = snackbarHost
        if (host != null) {
            scope.launch { host.showMessage(context.getString(R.string.task_toast_deleted, task.title)) }
        }
    }

    var deletingSeries by remember { mutableStateOf<Task?>(null) }
    deletingSeries?.let { task ->
        AlertDialog(
            onDismissRequest = { deletingSeries = null },
            title = { Text(stringResource(R.string.task_delete_series_title)) },
            text = { Text(stringResource(R.string.task_delete_series_message, task.title)) },
            dismissButton = {
                TextButton(onClick = { deletingSeries = null }) { Text(stringResource(R.string.action_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = { deletingSeries = null; deleteTask(task) }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item("controls") {
            TaskKindTabs(selected = state.kind, onSelect = viewModel::setKind)
            PlanFilters(state.filter, viewModel::setFilter)
        }
        if (state.loading) {
            item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
        } else if (state.isEmpty) {
            item("empty") {
                TaskEmptyState(
                    kind = state.kind,
                    filtered = state.isFiltered,
                    onCreateTask = onCreateTask,
                )
            }
        } else {
            items(state.tasks, key = { task -> "${task.id}:${task.occurrenceDate}" }) { task ->
                // 滑动操作保留在胶囊外层。
                // animateItem 让删除后的行淡出并把下面的行补上来，而不是"啪"地跳一格。
                SwipeToDeleteRow(
                    rowId = "${task.id}:${task.occurrenceDate}",
                    openRowId = openRowId,
                    onOpenRowChange = { openRowId = it },
                    onDelete = { if (task.repeat.isRepeating) deletingSeries = task else deleteTask(task) },
                    modifier = Modifier.animateItem(),
                ) {
                    TaskRow(
                        task = task,
                        // categoryId 可空，取不到分类时整块图标退化成通用任务图标。
                        category = task.categoryId?.let(state.categories::get),
                        today = state.today,
                        onToggle = { viewModel.setDone(task, !task.isCompleted) },
                        // 点行进编辑页前先清掉"滑开"标记：否则回来时这一行还记着自己开着。
                        onClick = {
                            openRowId = null
                            onOpenTask(task.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskKindTabs(selected: TaskKindTab, onSelect: (TaskKindTab) -> Unit) {
    PlanTabs(TaskKindTab.entries.map { stringResource(it.labelRes) }, selected.ordinal) {
        onSelect(TaskKindTab.entries[it])
    }
}

/**
 * 行外壳：左右都能滑开，露出 [Sizes.swipeActionWidth] 宽的删除区。
 *
 * 为什么"滑开露出按钮、点按钮才删"而不是滑到底直接删：手指滑到底和列表横向误触很难区分，
 * 一不小心任务就没了；露出按钮把"要不要删"这个决定留给第二次明确的点击。
 *
 * 为什么用 detectHorizontalDragGestures 而不是 Modifier.draggable：前者要等水平位移超过
 * touch slop 才接管事件，纵向滑动时事件原样交给 LazyColumn，两者不会互相抢手势。
 */
@Composable
private fun SwipeToDeleteRow(
    rowId: String,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val actionWidthPx = with(LocalDensity.current) { Sizes.swipeActionWidth.toPx() }
    // 位移用 Animatable + offset 的 lambda 版本：拖动时每帧只改绘制偏移、不触发重组，
    // 换成长列表里也不会因为每帧重组而掉帧。
    val offsetX = remember { Animatable(0f) }
    val isOpen = openRowId == rowId

    // 别的行滑开时本行自动收回（同时只有一行开着）。
    LaunchedEffect(isOpen) {
        if (!isOpen && offsetX.value != 0f) {
            offsetX.animateTo(0f, tween(SwipeSettleMillis))
        }
    }

    // 松手：滑过 40% 吸附到头，否则弹回；结果回写给页面，由页面统一管"谁开着"。
    val settle: () -> Unit = {
        scope.launch {
            val target = if (abs(offsetX.value) >= actionWidthPx * SwipeOpenFraction) {
                sign(offsetX.value) * actionWidthPx
            } else {
                0f
            }
            offsetX.animateTo(target, tween(SwipeSettleMillis))
            onOpenRowChange(if (target == 0f) null else rowId)
        }
    }

    // 手势被上层（纵向滚动）抢走时一律回到原位，不要停在半开的尴尬位置。
    val cancel: () -> Unit = {
        scope.launch {
            offsetX.animateTo(0f, tween(SwipeSettleMillis))
            onOpenRowChange(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TaskRowHeight)
            // 内容整体平移后会伸出边界，不裁掉的话它会盖住露出区域的另一半。
            .clipToBounds(),
    ) {
        // 左滑露右侧、右滑露左侧，两块样式一致，都垫在内容下面，内容不移开就点不到。
        if (offsetX.value < 0f) SwipeDeleteAction(
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = {
                onOpenRowChange(null)
                onDelete()
            },
        )
        if (offsetX.value > 0f) SwipeDeleteAction(
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = {
                onOpenRowChange(null)
                onDelete()
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TaskRowHeight)
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                // 行内容必须自带不透明底色：下面垫的两个删除区是满高的实色块，
                // 内容透明的话不滑动也能从左右两边透出来（实测就是"两行都挂着删除按钮"）。
                // 底色必须排在 offset 之后：排在前面会被当作"外层"的绘制，
                // 文字移走了、底板留在原地，反而把滑出来的删除区盖死了。
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(rowId) {
                    detectHorizontalDragGestures(
                        onDragStart = { onOpenRowChange(rowId) },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                offsetX.snapTo(
                                    (offsetX.value + dragAmount).coerceIn(-actionWidthPx, actionWidthPx),
                                )
                            }
                        },
                        onDragEnd = settle,
                        onDragCancel = cancel,
                    )
                },
        ) {
            content()
        }
    }
}

/**
 * 滑动露出的删除区：error 底色 + 白色垃圾桶 + 「删除」小字，整块区域就是按钮。
 *
 * 用 colorScheme.error / onError 而不是写死红色：深色主题下这两颗色依然保证图标与文字可读。
 */
@Composable
private fun SwipeDeleteAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(Sizes.swipeActionWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.error)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = SoftIcons.Delete,
            // 图标和下面的文字属于同一个按钮，重复描述会让读屏把「删除」念两遍。
            contentDescription = null,
            modifier = Modifier.size(Sizes.swipeActionIcon),
            tint = MaterialTheme.colorScheme.onError,
        )
        Spacer(modifier = Modifier.height(Spacing.xxs))
        Text(
            text = stringResource(R.string.action_delete),
            style = MaterialTheme.typography.labelSmall,
            fontSize = SwipeActionLabelSize,
            color = MaterialTheme.colorScheme.onError,
            maxLines = 1,
        )
    }
}

/** 空状态：三种空（筛选空 / 重复任务空 / 真的一条都没有）话术不同，下一步动作也不同。 */
@Composable
private fun TaskEmptyState(
    kind: TaskKindTab,
    filtered: Boolean,
    onCreateTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when {
        filtered -> stringResource(R.string.task_empty_filtered_title)
        kind == TaskKindTab.REPEATING -> stringResource(R.string.task_list_empty_repeating_title)
        else -> stringResource(R.string.task_list_empty_title)
    }
    val description = when {
        filtered -> stringResource(R.string.task_empty_filtered_desc)
        kind == TaskKindTab.REPEATING -> stringResource(R.string.task_list_empty_repeating_desc)
        else -> stringResource(R.string.task_empty_desc)
    }

    Column(
        modifier.padding(horizontal = Spacing.screenHorizontal, vertical = 18.dp)
            .fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp)).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(SoftIcons.Task, null, Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.clip(CircleShape).background(highlightBrush())
                .clickable(onClick = onCreateTask)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.action_create_task),
                color = Ink, fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Icon(SoftIcons.Outward, null, Modifier.size(18.dp), tint = Ink)
        }
    }
}

/** 首页与任务共用同一组筛选项，点“全部”即可回到默认范围。 */
@Composable
internal fun PlanFilters(selected: TaskFilter?, onSelect: (TaskFilter) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TaskFilter.entries.forEach { filter ->
            val active = selected == filter
            Box(
                Modifier.weight(if (filter == TaskFilter.UNDONE || filter == TaskFilter.DONE) 1.2f else 1f)
                    .heightIn(min = 44.dp).clip(CircleShape)
                    .selectable(active, role = Role.RadioButton) { onSelect(filter) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(filter.labelRes),
                    modifier = Modifier.background(if (active) scheme.onSurface else Color.Transparent, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 7.dp),
                    color = if (active) scheme.surface else scheme.onSurfaceVariant,
                    fontSize = 13.sp, lineHeight = 18.sp,
                )
            }
        }
    }
}

/**
 * 行高 72dp：44 图标 + 上下各 12 呼吸 + 4 余量（token 见 `Sizes.rowHeight`）。
 */
private val TaskRowHeight: Dp = Sizes.rowHeight
/**
 * 松手时"吸附到头"的阈值：滑过删除区宽度的 40% 就算用户想删。
 * 比例太小会让轻轻一划就把行拉到底，太大又显得黏手。
 */
private const val SwipeOpenFraction = 0.4f

/** 吸附 / 回弹的动画时长：再快像瞬移，再慢显得拖沓。 */
private const val SwipeSettleMillis = 180

/** 删除区文字 11sp：`labelSmall` 是 10sp，参考 App 这里用 11sp，只放大字号不动行高。 */
private val SwipeActionLabelSize = 11.sp

@Preview(showBackground = true, widthDp = 360, heightDp = 320)
@Composable
private fun TaskListRowPreview() {
    val base = Instant.parse("2026-03-10T09:00:00Z")
    EfficiencyTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                TaskRow(
                    task = Task(
                        id = 1L,
                        title = "写周报",
                        createdAt = base,
                        updatedAt = base,
                        dueAt = base,
                        repeat = Repeat.daily(),
                    ),
                    category = null,
                    today = LocalDate.of(2026, 3, 10),
                    onToggle = {},
                    onClick = {},
                )
                TaskRow(
                    task = Task(
                        id = 2L,
                        title = "已经做完的事",
                        status = com.mylife.efficiency.domain.model.TaskStatus.DONE,
                        createdAt = base,
                        updatedAt = base,
                    ),
                    category = null,
                    today = LocalDate.of(2026, 3, 10),
                    onToggle = {},
                    onClick = {},
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 200)
@Composable
private fun TaskKindTabsPreview() {
    EfficiencyTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                TaskKindTabs(selected = TaskKindTab.SINGLE, onSelect = {})
                PlanFilters(TaskFilter.ALL) { }
            }
        }
    }
}
