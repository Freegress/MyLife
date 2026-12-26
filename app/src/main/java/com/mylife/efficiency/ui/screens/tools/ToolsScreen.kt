package com.mylife.efficiency.ui.screens.tools

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.ui.theme.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

enum class ToolEntry(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val available: Boolean = true,
) {
    Calendar(R.string.tools_calendar, SoftIcons.Calendar),
    Interval(R.string.tools_interval, SoftIcons.Alarm),
    Quadrants(R.string.tools_quadrants, SoftIcons.Quadrants),
    Anniversaries(R.string.tools_anniversaries, SoftIcons.Heart),
    Notes(R.string.tools_notes, SoftIcons.Note, available = false),
    Calculator(R.string.tools_calculator, SoftIcons.Calculator, available = false),
    ;

    companion object {
        /**
         * 默认顺序（转发到 [ToolOrder.defaultOrder]，保证只有一处定义）。
         *
         * `AppSettings.toolsOrder` 的注释就是指向这个名字，ViewModel 侧读它即可。
         */
        val defaultOrder: List<ToolEntry> get() = ToolOrder.defaultOrder
    }
}

/** 拖拽抬起时卡片的放大倍率（1.05 够看出"被拿起来"，再大就会盖住邻居）。 */
private const val DraggedTileScale = 1.05f

/**
 * 工具网格页（参考 Life Companion 的 Tools）。
 *
 * 结构：两列小卡片（高 [Sizes.toolTileHeight]=112dp、圆角 [Sizes.toolTileRadius]=20dp），
 * 卡内是「居中的图标圆环 [Sizes.toolCircle] + 正下方居中的名称」，不再是左上角圆环 + 左下名称
 * —— 参考 App 的圆环和文字都压在卡片中轴上，卡片变小以后靠左对齐会显得歪。
 *
 * 长按卡片进入拖拽换位：松手才回调 [onReorder]，顺序由调用方（ViewModel + DataStore）持久化；
 * 页面自己只维护一份乐观顺序，避免拖拽过程中每帧写盘。具体跳哪个路由由 NavHost 决定
 * （页面不认识路由，方便单测）。
 *
 * @param entries 当前顺序（已按持久化的工具顺序解析好），默认即 [ToolOrder.defaultOrder]
 * @param onReorder 拖拽结束后的新顺序，调用方负责落盘
 */
@Composable
fun ToolsScreen(
    onOpen: (ToolEntry) -> Unit,
    entries: List<ToolEntry> = ToolOrder.defaultOrder,
    pendingCount: Int = 0,
    nextAnniversary: Long? = null,
    onReorder: (List<ToolEntry>) -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    // 拖拽期间的乐观顺序：手指每跨过一格就换位，失败/取消时退回 entries。
    var order by remember { mutableStateOf(entries) }
    var draggingEntry by remember { mutableStateOf<ToolEntry?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalHapticFeedback.current

    // 外部顺序变化（首次从 DataStore 读到、别处改了顺序）时同步过来；拖拽中不打断手势。
    LaunchedEffect(entries) {
        if (draggingEntry == null) order = entries
    }

    // pointerInput 的协程只在 key 变化时重建，闭包里读不到"最新"的普通参数，
    // 所以需要跨重组更新的回调走 rememberUpdatedState。
    val latestOnReorder by rememberUpdatedState(onReorder)
    val latestEntries by rememberUpdatedState(entries)

    /**
     * 把手势位移换算成「应该落在哪一格」并即时换位。
     *
     * 换位后卡片的基线位置跳到了目标槽位，所以要把这段槽位位移从 dragOffset 里扣掉，
     * 否则卡片会在换位的瞬间"瞬移"一下。
     */
    fun dragBy(delta: Offset) {
        val dragged = draggingEntry ?: return
        dragOffset += delta
        val items = gridState.layoutInfo.visibleItemsInfo
        val currentIndex = order.indexOf(dragged)
        val draggedInfo = items.firstOrNull { it.index == currentIndex } ?: return
        val pointerCenter = Offset(
            x = draggedInfo.offset.x + draggedInfo.size.width / 2f + dragOffset.x,
            y = draggedInfo.offset.y + draggedInfo.size.height / 2f + dragOffset.y,
        )
        val targetInfo = items.filter { it.index in order.indices }.minByOrNull { item ->
            val centerX = item.offset.x + item.size.width / 2f
            val centerY = item.offset.y + item.size.height / 2f
            val dx = centerX - pointerCenter.x
            val dy = centerY - pointerCenter.y
            dx * dx + dy * dy
        } ?: return
        if (targetInfo.index == currentIndex) return

        dragOffset -= Offset(
            x = (targetInfo.offset.x - draggedInfo.offset.x).toFloat(),
            y = (targetInfo.offset.y - draggedInfo.offset.y).toFloat(),
        )
        order = ToolOrder.move(order, currentIndex, targetInfo.index)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(order, key = { _, entry -> entry.name }) { index, entry ->
            val isDragging = draggingEntry == entry
            ToolTile(
                entry = entry,
                isDragging = isDragging,
                pendingCount = pendingCount, nextAnniversary = nextAnniversary,
                onClick = { if (!isDragging) onOpen(entry) },
                modifier = Modifier
                    // 被拖的那张由 translation 接管，再叠加换位动画会打架，所以只给其余卡片加。
                    .then(if (isDragging) Modifier else Modifier.animateItem())
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationX = dragOffset.x
                            translationY = dragOffset.y
                            scaleX = DraggedTileScale
                            scaleY = DraggedTileScale
                        }
                    }
                    .pointerInput(entry) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingEntry = entry
                                dragOffset = Offset.Zero
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, dragAmount ->
                                // 消费掉事件，否则外层网格会把它当成滚动。
                                change.consume()
                                dragBy(dragAmount)
                            },
                            onDragEnd = {
                                draggingEntry = null
                                dragOffset = Offset.Zero
                                latestOnReorder(order)
                            },
                            onDragCancel = {
                                // 手势被系统打断（来电、返回手势）：顺序退回外部状态，不写盘。
                                draggingEntry = null
                                dragOffset = Offset.Zero
                                order = latestEntries
                            },
                        )
                    },
            )
        }
        item(key = "shortcuts", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(stringResource(R.string.tool_shortcuts), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface)) {
                    Shortcut(SoftIcons.Stats, R.string.tools_stats, onOpenStats)
                    Shortcut(SoftIcons.Flag, R.string.tools_goals, onOpenGoals)
                    Shortcut(SoftIcons.Category, R.string.tools_categories, onOpenCategories)
                }
            }
        }
    }
}

@Composable
private fun Shortcut(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp).height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(21.dp))
        Text(stringResource(label), Modifier.weight(1f).padding(start = 12.dp), fontSize = 15.sp)
        Icon(SoftIcons.Outward, null, Modifier.size(18.dp))
    }
}

@Composable
private fun ToolTile(
    entry: ToolEntry,
    isDragging: Boolean,
    pendingCount: Int,
    nextAnniversary: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 配色跟着工具本身走（ordinal），不跟位置走：拖拽换位后卡片颜色不该跟着变。
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val color = when (entry) {
        ToolEntry.Calendar -> Paper
        ToolEntry.Interval -> Ink
        else -> scheme.onBackground
    }
    val fill = when (entry) {
        ToolEntry.Calendar -> Modifier.background(espressoBrush())
        ToolEntry.Interval -> Modifier.background(highlightBrush())
        ToolEntry.Quadrants, ToolEntry.Notes -> Modifier.background(scheme.surface)
        ToolEntry.Anniversaries -> Modifier.background(androidx.compose.ui.graphics.lerp(scheme.surface, LocalHighlight.current, 0.18f))
        ToolEntry.Calculator -> Modifier.border(1.dp, scheme.outline, shape)
    }
    Column(
        modifier = modifier.fillMaxWidth().height(154.dp)
            .then(if (isDragging) Modifier.shadow(Sizes.toolDragElevation, shape) else Modifier)
            .clip(shape).then(fill).clickable(onClick = onClick).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(entry.icon, null, Modifier.size(23.dp), tint = color)
            Spacer(Modifier.weight(1f))
            if (entry.available) {
                Icon(SoftIcons.Outward, null, Modifier.size(20.dp), tint = color)
            } else {
                Text(stringResource(R.string.tools_waiting), color = scheme.onSurfaceVariant,
                    modifier = Modifier.border(0.8.dp, scheme.outline, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        if (entry == ToolEntry.Calendar || entry == ToolEntry.Interval) {
            val now by produceState(initialValue = LocalDateTime.now()) {
                while (true) {
                    value = LocalDateTime.now()
                    delay((60 - value.second) * 1000L)
                }
            }
            val pattern = if (entry == ToolEntry.Calendar) "MM/dd" else "HH:mm"
            Text(now.format(DateTimeFormatter.ofPattern(pattern)), color = color, fontSize = 34.sp,
                lineHeight = 40.sp, letterSpacing = (-1.5).sp, maxLines = 1)
        }
        if (entry == ToolEntry.Quadrants || entry == ToolEntry.Anniversaries) {
            val value = when {
                entry == ToolEntry.Quadrants -> stringResource(R.string.quadrant_count, pendingCount)
                nextAnniversary == null -> stringResource(R.string.anniversary_no_upcoming)
                nextAnniversary == 0L -> stringResource(R.string.task_filter_today)
                else -> stringResource(R.string.anniversary_days, nextAnniversary)
            }
            Text(value, fontSize = 20.sp, lineHeight = 32.sp, color = color, maxLines = 1)
        }
        Text(stringResource(entry.labelRes), color = color, style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ToolsPreview() {
    EfficiencyTheme {
        ToolsScreen(onOpen = {})
    }
}
