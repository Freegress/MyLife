package com.mylife.efficiency.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.*
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.LocalDate

/** 周视图和月视图共用同一套日期单元，手势只在日期区域内生效。 */
@Composable
internal fun DateStrip(
    dates: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    onSelect: (LocalDate) -> Unit,
    marker: @Composable (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val toggle = stringResource(if (expanded) R.string.agenda_collapse else R.string.agenda_expand)
    val expand by rememberUpdatedState(onExpand)
    fun step(amount: Long) = onSelect(if (expanded) selected.plusMonths(amount) else selected.plusWeeks(amount))
    val turn by rememberUpdatedState<(Long) -> Unit> { step(it) }
    Column(
        Modifier.fillMaxWidth().testTag("agenda-calendar")
            .pointerInput(expanded) {
                var travel = 0f
                detectHorizontalDragGestures(
                    onDragStart = { travel = 0f },
                    onHorizontalDrag = { change, delta -> change.consume(); travel += delta },
                    onDragEnd = {
                        if (travel < -40.dp.toPx()) turn(1)
                        if (travel > 40.dp.toPx()) turn(-1)
                    },
                )
            }
            .pointerInput(expanded) {
                var distance = 0f
                detectVerticalDragGestures(
                    onDragStart = { distance = 0f },
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        distance += delta
                    },
                    onDragEnd = {
                        if (distance > 24.dp.toPx()) expand(true)
                        if (distance < -24.dp.toPx()) expand(false)
                    },
                )
            }.padding(horizontal = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(CircleShape).clickable(onClickLabel = toggle) { onExpand(!expanded) }
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.agenda_month, selected.monthValue),
                    fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp)
                Text(selected.year.toString(), color = colors.onSurfaceVariant, fontSize = 17.sp,
                    modifier = Modifier.padding(start = 8.dp))
                Icon(if (expanded) SoftIcons.Up else SoftIcons.Down, toggle, Modifier.size(20.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { step(-1) }) {
                Icon(SoftIcons.Previous, stringResource(if (expanded) R.string.agenda_previous_month else R.string.agenda_previous_week))
            }
            IconButton(onClick = { step(1) }) {
                Icon(SoftIcons.Next, stringResource(if (expanded) R.string.agenda_next_month else R.string.agenda_next_week))
            }
        }
        Row {
            dates.take(7).forEach { date ->
                Box(Modifier.weight(1f).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                    Text(DateTimeFormat.weekShort(date), color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
        Column(Modifier.animateContentSize(animationSpec = tween(260))) {
            dates.chunked(7).forEach { week ->
                Row {
                    week.forEach { day ->
                        val chosen = selected == day
                        val outside = expanded && selected.month != day.month
                        Column(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                                .selectable(chosen, role = Role.Button) { onSelect(day) }
                                .semantics { contentDescription = day.toString() },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(if (expanded) 36.dp else 40.dp).clip(CircleShape)
                                    .then(when {
                                        chosen -> Modifier.background(highlightBrush())
                                        day == today -> Modifier.border(1.5.dp, LocalHighlight.current, CircleShape)
                                        else -> Modifier
                                    }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    day.dayOfMonth.toString(),
                                    fontSize = if (expanded) 16.sp else 18.sp, lineHeight = 20.sp,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        chosen -> readableOn(LocalHighlight.current)
                                        outside -> colors.onBackground.copy(alpha = 0.4f)
                                        else -> colors.onBackground
                                    },
                                )
                            }
                            Box(Modifier.height(if (expanded) 12.dp else 21.dp), contentAlignment = Alignment.Center) {
                                marker(day)
                            }
                        }
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(22.dp).clickable(onClickLabel = toggle) { onExpand(!expanded) },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(34.dp, 4.dp).background(colors.onBackground.copy(alpha = 0.26f), CircleShape))
        }
    }
}
