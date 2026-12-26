package com.mylife.efficiency.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.AddFab
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.LocalHighlight

@Composable
fun EfficiencyBottomBar(
    current: TabDestination,
    onSelect: (TabDestination) -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<TabDestination> = TabDestination.bottomBarTabs,
) {
    Row(
        modifier = modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabStrip(current, tabs, onSelect, Modifier.weight(1f))
        val settings = current == TabDestination.Tools || current == TabDestination.Focus
        AddFab(
            onClick = onAction,
            icon = if (settings) Icons.Outlined.Settings else Icons.Filled.Add,
            contentDescription = stringResource(
                when (current) {
                    TabDestination.Tasks -> R.string.action_add_task
                    TabDestination.Habits -> R.string.action_create_habit
                    TabDestination.Tools, TabDestination.Focus -> R.string.drawer_settings
                    else -> R.string.daily_create
                },
            ),
            modifier = Modifier.size(64.dp),
        )
    }
}

@Composable
private fun TabStrip(
    current: TabDestination,
    tabs: List<TabDestination>,
    onSelect: (TabDestination) -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = LocalHighlight.current
    val shape = RoundedCornerShape(26.dp)
    val selectedIndex = tabs.indexOf(current)
    // 用实际标签顺序定位，隐藏或调整标签后指示线仍跟随当前页。
    val position by animateFloatAsState(
        targetValue = (selectedIndex + 0.5f) / tabs.size.coerceAtLeast(1),
        animationSpec = tween(230),
        label = "tabIndicator",
    )
    Row(
        modifier = modifier
            .shadow(3.dp, shape)
            .clip(shape)
            .background(scheme.surface)
            .padding(horizontal = 5.dp)
            .selectableGroup()
            .drawBehind {
                if (selectedIndex >= 0) {
                    val center = size.width * if (layoutDirection == LayoutDirection.Ltr) position else 1f - position
                    val half = 9.dp.toPx()
                    val y = 1.5.dp.toPx()
                    drawLine(accent, Offset(center - half, y), Offset(center + half, y), 3.dp.toPx(), StrokeCap.Round)
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val selected = tab == current
            val tint by animateColorAsState(
                targetValue = if (selected) scheme.onSurface else lerp(scheme.onSurfaceVariant, scheme.surface, 0.12f),
                animationSpec = tween(160),
                label = "tabTint",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .selectable(selected, role = Role.Tab, onClick = { if (!selected) onSelect(tab) })
                    .padding(vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = null,
                    modifier = Modifier.size(if (selected) 26.dp else 24.dp),
                    tint = tint,
                )
                Text(
                    text = stringResource(tab.labelRes),
                    color = tint,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun BottomBarPreview() {
    EfficiencyTheme {
        EfficiencyBottomBar(current = TabDestination.Home, onSelect = {}, onAction = {})
    }
}
