package com.mylife.efficiency.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.anchorDate
import com.mylife.efficiency.domain.model.movedTo
import java.time.Instant
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.ui.components.*
import com.mylife.efficiency.ui.screens.habits.*
import com.mylife.efficiency.ui.theme.*
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.ZoneId

private fun HomeDayEntry.symbol(category: Category?): ImageVector = when (this) {
    is HomeTaskEntry -> (task.iconKey ?: category?.iconKey)?.let(CategoryIcons::of) ?: SoftIcons.Task
    is HomeHabitEntry -> if (habit.iconKey.isBlank()) SoftIcons.Heart else CategoryIcons.of(habit.iconKey)
    is HomeEventEntry -> category?.let { CategoryIcons.of(it.iconKey) } ?: SoftIcons.Calendar
}

private fun HomeDayEntry.tint(category: Category?, accent: Color): Color = when (this) {
    is HomeTaskEntry -> Color(task.colorArgb ?: category?.colorArgb ?: DefaultTaskColor)
    is HomeHabitEntry -> Color(habit.colorArgb)
    is HomeEventEntry -> (event.colorArgb ?: category?.colorArgb)?.let { Color(it) } ?: accent
}

@Composable
internal fun AgendaMarkers(entries: List<HomeDayEntry>, categories: Map<Long, Category>, compact: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else (-2).dp)) {
        entries.asSequence().filterNot { it.done }.take(3).forEach { entry ->
            val category = categories[entry.categoryId]
            val color = entry.tint(category, LocalHighlight.current)
            Box(
                Modifier.size(if (compact) 5.dp else 15.dp).background(color, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (!compact) Icon(entry.symbol(category), null, Modifier.size(9.dp),
                    tint = if (color.luminance() > 0.27f) Ink else Color.White)
            }
        }
    }
}

@Composable
internal fun NowLine(now: Instant, zone: ZoneId, modifier: Modifier) {
    val accent = LocalHighlight.current
    Row(modifier.height(28.dp).padding(start = 10.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(DateTimeFormat.timeOf(now, zone), fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
            color = readableOn(accent), modifier = Modifier.background(accent, CircleShape)
                .padding(horizontal = 8.dp, vertical = 3.dp))
        Spacer(Modifier.width(5.dp))
        Box(Modifier.size(7.dp).background(accent, CircleShape))
        Spacer(Modifier.weight(1f).height(1.dp).background(accent.copy(alpha = 0.68f)))
    }
}

internal fun Task.dragStartAt(steps: Int, zone: ZoneId): Instant {
    val time = (plannedStartAt ?: dueAt ?: plannedEndAt)?.atZone(zone)?.toLocalTime()
    val minutes = ((time?.toSecondOfDay()?.div(60) ?: 540) + steps * 15).coerceIn(0, 1439)
    return anchorDate(zone).atTime(minutes / 60, minutes % 60).atZone(zone).toInstant()
}

@Composable
internal fun TimelineRow(
    entry: HomeDayEntry,
    category: Category?,
    zone: ZoneId,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onCheck: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onMove: (Task, Instant) -> Unit = { _, _ -> },
) {
    val task = (entry as? HomeTaskEntry)?.task
    val move by rememberUpdatedState(onMove)
    val haptic = LocalHapticFeedback.current
    var preview by remember(task) { mutableStateOf<Instant?>(null) }
    val drag = if (task == null) Modifier else Modifier.testTag("timeline-${task.id}")
        .pointerInput(task, zone) {
            var travel = 0f
            var steps = 0
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    travel = 0f
                    steps = 0
                    preview = task.dragStartAt(0, zone)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDrag = { change, delta ->
                    change.consume()
                    travel += delta.y
                    steps = (travel / 10.dp.toPx()).roundToInt()
                    preview = task.dragStartAt(steps, zone)
                },
                onDragCancel = { preview = null },
                onDragEnd = {
                    val time = preview
                    preview = null
                    if (steps != 0 && time != null && time != entry.startAt) move(task, time)
                },
            )
        }
    val scheme = MaterialTheme.colorScheme
    val color = entry.tint(category, LocalHighlight.current)
    val done = entry.done
    val symbolColor = if (done) Color(0xFFD6D7D3) else color
    val muted = if (done) scheme.onSurfaceVariant.copy(alpha = 0.72f) else scheme.onSurfaceVariant
    val title = when (entry) {
        is HomeTaskEntry -> entry.task.title
        is HomeHabitEntry -> entry.habit.name
        is HomeEventEntry -> entry.event.title
    }
    val repeat = when (entry) {
        is HomeTaskEntry -> entry.task.repeat
        is HomeHabitEntry -> entry.habit.repeat
        is HomeEventEntry -> entry.event.repeat
    }
    val numeric = entry is HomeHabitEntry && entry.habit.recordType != HabitRecordType.CHECK
    val meta = when (entry) {
        is HomeTaskEntry -> category?.name ?: stringResource(R.string.home_tag_task)
        is HomeHabitEntry -> when {
            entry.state == HabitDayState.SKIPPED -> stringResource(R.string.habit_state_skipped)
            numeric -> entry.habit.editableAmount(entry.record?.value ?: 0.0) + " / " + entry.habit.targetLabel()
            else -> stringResource(R.string.home_tag_habit)
        }
        is HomeEventEntry -> entry.event.location.ifBlank { category?.name ?: stringResource(R.string.home_tag_event) }
    }
    val start = preview ?: entry.startAt
    val allDay = entry is HomeEventEntry && entry.event.allDay
    val end = when (entry) {
        is HomeTaskEntry -> (preview?.let(entry.task::movedTo) ?: entry.task).plannedEndAt
        is HomeEventEntry -> entry.endAt
        is HomeHabitEntry -> null
    }
    val track = scheme.onSurfaceVariant.copy(alpha = 0.26f)
    Row(
        modifier.then(drag)
            .then(if (preview != null) Modifier.background(LocalHighlight.current.copy(alpha = 0.16f)) else Modifier)
            .clickable(onClick = onOpen).heightIn(min = 88.dp).padding(start = 8.dp, end = 5.dp)
            .drawBehind {
                val x = 79.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
                if (!first || !last) drawLine(
                    track, Offset(x, if (first) center.y else 0f), Offset(x, if (last) center.y else size.height),
                    2.dp.toPx(), StrokeCap.Round, dash,
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(53.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when {
                    allDay -> stringResource(R.string.home_entry_all_day)
                    start == null -> stringResource(R.string.agenda_flexible)
                    else -> DateTimeFormat.timeOf(start, zone)
                },
                color = muted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1,
            )
            if (!allDay && end != null && end != start) {
                Text(DateTimeFormat.timeOf(end, zone), color = muted.copy(alpha = 0.75f),
                    fontSize = 11.sp, lineHeight = 16.sp, maxLines = 1)
            }
        }
        Box(Modifier.size(52.dp).background(symbolColor, CircleShape), contentAlignment = Alignment.Center) {
            Icon(entry.symbol(category), null, Modifier.size(24.dp),
                tint = when {
                    done -> Color(0xFF80837E)
                    color.luminance() > 0.27f -> Ink
                    else -> Color.White
                })
        }
        Column(Modifier.weight(1f).padding(start = 13.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (preview == null) meta else stringResource(R.string.timeline_adjust_time, DateTimeFormat.timeOf(requireNotNull(start), zone)),
                    color = if (preview == null) muted else scheme.onSurface,
                    fontWeight = if (preview == null) FontWeight.Normal else FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (repeat.isRepeating) Icon(SoftIcons.Repeat, null, Modifier.size(14.dp), muted)
                if (entry.hasReminder) Icon(SoftIcons.Bell, null, Modifier.size(12.dp), muted)
            }
            Text(title, color = if (done) muted else scheme.onSurface, fontWeight = FontWeight.Medium,
                fontSize = 17.sp, lineHeight = 23.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onCheck != null) {
            val action = stringResource(when {
                numeric -> R.string.habit_edit_record
                entry is HomeHabitEntry -> if (done) R.string.habit_undo_today else R.string.habit_check_today
                done -> R.string.task_reopen
                else -> R.string.action_mark_done
            })
            Box(
                Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = action }
                    .then(if (numeric) Modifier.clickable(role = Role.Button, onClick = onCheck)
                        else Modifier.toggleable(done, role = Role.Checkbox) { onCheck() }),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Box(Modifier.size(24.dp).background(Color(0xFFA9ADA6), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(SoftIcons.Check, null, Modifier.size(16.dp), Color.White)
                    }
                } else {
                    Box(Modifier.size(23.dp).border(2.dp, lerp(color, scheme.onSurface, 0.23f), CircleShape))
                }
            }
        } else if (done) {
            Icon(SoftIcons.Check, null, Modifier.padding(horizontal = 14.dp).size(20.dp), muted)
        } else {
            Icon(SoftIcons.Outward, null, Modifier.padding(horizontal = 15.dp).size(18.dp), scheme.outline)
        }
    }
}
