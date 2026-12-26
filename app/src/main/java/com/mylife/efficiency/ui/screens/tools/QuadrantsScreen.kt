package com.mylife.efficiency.ui.screens.tools

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.ui.theme.*

@Composable
internal fun QuadrantsScreen(
    onCreate: (Priority) -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: PlannerViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val groups by viewModel.quadrants.collectAsStateWithLifecycle()
    QuadrantGrid(groups, onCreate, onOpen, viewModel::complete, viewModel::move)
}

private enum class Quadrant(val numeral: String, val title: Int, val priority: Priority, val label: Int) {
    FIRST("Ⅰ", R.string.quadrant_first, Priority.URGENT, R.string.priority_urgent),
    SECOND("Ⅱ", R.string.quadrant_second, Priority.HIGH, R.string.priority_high),
    THIRD("Ⅲ", R.string.quadrant_third, Priority.MEDIUM, R.string.priority_medium),
    FOURTH("Ⅳ", R.string.quadrant_fourth, Priority.LOW, R.string.priority_low),
}

/** 手指位置、卡片边界统一用根布局坐标。预览浮在网格上，离开原列表不会被裁掉。 */
private class QuadrantDrag {
    val bounds = mutableMapOf<Priority, Rect>()
    var origin = Offset.Zero
    var task by mutableStateOf<Task?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<Priority?>(null)

    fun point(at: Offset) {
        pointer = at
        target = bounds.entries.firstOrNull { at in it.value }?.key?.takeUnless { it == task?.priority }
    }

    fun cancel() {
        task = null
        target = null
    }
}

@Composable
internal fun QuadrantGrid(
    groups: Map<Priority, List<Task>>,
    onCreate: (Priority) -> Unit,
    onOpen: (Long) -> Unit,
    onComplete: (Task) -> Unit,
    onMove: (Task, Priority) -> Unit = { _, _ -> },
) {
    val drag = remember { QuadrantDrag() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)
        .onGloballyPositioned { drag.origin = it.positionInRoot() }) {
        val height = ((maxHeight - 66.dp) / 2).coerceAtLeast(200.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Quadrant.entries.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { quadrant ->
                        QuadrantCard(
                            quadrant, groups[quadrant.priority].orEmpty(), { onCreate(quadrant.priority) },
                            onOpen, onComplete, drag, onMove, Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
            Text(stringResource(R.string.quadrant_hint), color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 5.dp))
        }
        drag.task?.let { task ->
            val accent = (drag.target ?: task.priority).badgeColor(LocalHighlight.current)
            val width = maxWidth * 0.52f
            val limit = maxWidth - width
            val heightLimit = (maxHeight - 54.dp).coerceAtLeast(0.dp)
            Surface(
                modifier = Modifier.offset {
                    val local = drag.pointer - drag.origin
                    IntOffset(
                        (local.x - width.toPx() / 2).roundToInt().coerceIn(0, limit.roundToPx()),
                        (local.y - 64.dp.toPx()).roundToInt().coerceIn(0, heightLimit.roundToPx()),
                    )
                }.width(width).height(50.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(2.dp, accent),
                shadowElevation = 8.dp,
            ) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Spacer(Modifier.size(10.dp).background(accent, CircleShape))
                    Text(task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun QuadrantCard(
    quadrant: Quadrant,
    tasks: List<Task>,
    onCreate: () -> Unit,
    onOpen: (Long) -> Unit,
    onComplete: (Task) -> Unit,
    drag: QuadrantDrag,
    onMove: (Task, Priority) -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(quadrant.title)
    val label = stringResource(R.string.quadrant_add, title)
    val tint = quadrant.priority.badgeColor(LocalHighlight.current)
    val target = drag.target == quadrant.priority
    val shape = RoundedCornerShape(22.dp)
    val haptic = LocalHapticFeedback.current
    val move by rememberUpdatedState(onMove)
    Column(modifier.testTag("quadrant-${quadrant.priority}")
        .onGloballyPositioned { drag.bounds[quadrant.priority] = it.boundsInRoot() }
        .clip(shape).background(scheme.surfaceContainerLowest)
        .then(if (target) Modifier.border(2.dp, tint, shape).background(tint.copy(alpha = 0.12f)) else Modifier)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = label, onClick = onCreate)
                .padding(start = 10.dp, end = 7.dp, top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(26.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                Text(quadrant.numeral, color = readableOn(tint), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f).padding(horizontal = 5.dp)) {
                Text(title, color = scheme.onSurface, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.quadrant_priority, stringResource(quadrant.label)),
                    color = scheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 17.sp)
            }
            Icon(SoftIcons.Add, label, Modifier.size(18.dp), tint = scheme.onSurface)
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = scheme.onSurface.copy(alpha = 0.09f))
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize().clickable(onClickLabel = label, onClick = onCreate),
                contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.quadrant_empty), color = scheme.onSurfaceVariant, fontSize = 13.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 5.dp)) {
                items(tasks, key = { it.id }) { task ->
                    var origin by remember { mutableStateOf(Offset.Zero) }
                    DisposableEffect(task.id) {
                        onDispose { if (drag.task?.id == task.id) drag.cancel() }
                    }
                    Row(
                        Modifier.fillMaxWidth().animateItem().testTag("quadrant-task-${task.id}")
                            .onGloballyPositioned { origin = it.positionInRoot() }
                            .alpha(if (drag.task?.id == task.id) 0.32f else 1f)
                            .pointerInput(task.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        drag.task = task
                                        drag.point(origin + it)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val previous = drag.target
                                        drag.point(origin + change.position)
                                        if (previous != drag.target && drag.target != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onDragCancel = drag::cancel,
                                    onDragEnd = {
                                        drag.target?.let { move(task, it) }
                                        drag.cancel()
                                    },
                                )
                            }
                            .clickable { onOpen(task.id) }.padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val action = stringResource(R.string.action_mark_done)
                        Box(Modifier.size(42.dp, 48.dp).semantics { contentDescription = action + " " + task.title }
                            .toggleable(false, role = Role.Checkbox) { onComplete(task) },
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.size(18.dp).border(1.6.dp, scheme.outline, RoundedCornerShape(6.dp)))
                        }
                        Text(task.title, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 7.dp))
                    }
                }
            }
        }
    }
}
