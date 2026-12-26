package com.mylife.efficiency.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.ui.theme.Ink
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.taskTimeLabel
import java.time.LocalDate
import java.time.ZoneId

internal const val DefaultTaskColor = 0xFFE6F761

/** 首页和任务页共用。左侧圆形与正文都可进入编辑，尾部的勾选有独立的触摸区域。 */
@Composable
fun TaskRow(
    task: Task,
    category: Category?,
    today: LocalDate,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    PlanRow(
        name = task.title,
        subtitle = taskTimeLabel(task, today, zone).ifEmpty { stringResource(R.string.task_unscheduled) },
        icon = (task.iconKey ?: category?.iconKey)?.let(CategoryIcons::of) ?: SoftIcons.Task,
        iconLabel = category?.name ?: stringResource(R.string.task_tag_label),
        color = Color(task.colorArgb ?: category?.colorArgb ?: DefaultTaskColor),
        done = task.isCompleted, onClick = onClick, onToggle = onToggle,
        action = stringResource(if (task.isCompleted) R.string.task_reopen else R.string.action_mark_done),
        openLabel = stringResource(R.string.task_edit_title), modifier = modifier,
    )
}

/** 任务、习惯共用圆形图标和胶囊。点击正文与操作尾部的打卡圈互不干扰。 */
@Composable
internal fun PlanRow(
    name: String,
    subtitle: String,
    icon: ImageVector,
    iconLabel: String,
    color: Color,
    done: Boolean,
    onClick: () -> Unit,
    onToggle: (() -> Unit)?,
    action: String,
    openLabel: String,
    modifier: Modifier = Modifier,
    valueEntry: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.4f
    val badge by animateColorAsState(
        if (done) Color(0xFFD2D3CF) else color,
        label = "Plan badge",
    )
    val pill by animateColorAsState(
        if (done) Color(0xFFDFE0DD) else scheme.surfaceContainerLowest,
        label = "Plan body",
    )
    val title = if (done) Color(0xFF696C67) else scheme.onSurface
    val sub = if (done) Color(0xFF6C706A) else scheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = Sizes.rowHeight).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(60.dp).clip(CircleShape).background(badge)
                .clickable(onClick = onClick, role = Role.Button, onClickLabel = openLabel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = iconLabel,
                tint = when {
                    done -> Color(0xFF82857F)
                    badge.luminance() > 0.27f -> Ink
                    else -> Color.White
                }, modifier = Modifier.size(27.dp))
        }
        Row(
            Modifier.weight(1f).heightIn(min = 60.dp).clip(CircleShape).background(pill)
                .clickable(role = Role.Button, onClick = onClick).padding(start = 19.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(name, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
                    color = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle,
                    fontSize = 12.sp, lineHeight = 17.sp, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = action }
                    .then(when {
                        onToggle == null -> Modifier
                        valueEntry -> Modifier.clickable(role = Role.Button, onClick = onToggle)
                        else -> Modifier.toggleable(done, role = Role.Checkbox) { onToggle() }
                    }),
                contentAlignment = Alignment.Center,
            ) {
                if (onToggle == null && !done) {
                    Box(Modifier.size(16.dp, 3.dp).background(scheme.outline, CircleShape))
                } else if (done) {
                    Box(Modifier.size(25.dp).background(Color(0xFFA9ADA6), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(SoftIcons.Check, null, Modifier.size(16.dp), tint = Color.White)
                    }
                } else {
                    Box(Modifier.size(25.dp).border(1.8.dp,
                        if (dark) Color(0xFFB4B5B0) else Color(0xFFA1A49C), CircleShape))
                }
            }
        }
    }
}

@Composable
internal fun PlanTabs(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selectedIndex
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier.weight(1f).height(44.dp).clip(CircleShape)
                    .background(if (active) scheme.onBackground else Color.Transparent)
                    .border(1.dp, if (active) scheme.onBackground else scheme.outline, CircleShape)
                    .selectable(selected = active, role = Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, color = if (active) scheme.background else scheme.onBackground)
            }
        }
    }
}
