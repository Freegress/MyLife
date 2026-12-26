package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.LocalHighlight
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * 左侧边栏抽屉（参考 HabitNow 的抽屉）。
 *
 * 阶段 8 把"设置"从底部栏搬到抽屉里，同时把原本藏在「更多」页第二层的
 * 分类 / 统计 / 目标 也提到抽屉一等入口，在抽屉里再加一个「自定义」入口。
 *
 * 视觉约定（与参考 App 对齐）：
 * - 抽屉宽度屏宽的 80%，右侧两角圆角 24dp；
 * - 底色用页面背景色（不是纯白），与主界面同色系；
 * - 顶部是品牌名（前半主色、后半主文字）+ 星期 + 日期两行次级文字；
 * - 条目 = 描边图标 + 16sp 文字，组与组之间用 1dp 分隔线；
 * - 条目本身的点击区域整行可点，点完自动收起抽屉。
 */
@Composable
fun AppDrawer(
    drawerState: DrawerState,
    today: LocalDate,
    onOpenCategories: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val closeThen: (() -> Unit) -> Unit = { action ->
        scope.launch { drawerState.close() }
        action()
    }

    ModalDrawerSheet(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(Sizes.drawerWidthFraction),
        drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
        drawerContainerColor = MaterialTheme.colorScheme.background,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg),
        ) {
            Spacer(modifier = Modifier.height(Spacing.xxl))
            DrawerBrand()
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = DateTimeFormat.weekName(today),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                // 上一行已经是星期几，这里只报"几月几日"，别重复一遍周五。
                text = DateTimeFormat.monthDayOf(today),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
            Spacer(modifier = Modifier.height(Spacing.lg))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DrawerGroupLabel(stringResource(R.string.drawer_group_browse))
            DrawerItem(
                icon = SoftIcons.Category,
                label = stringResource(R.string.drawer_categories),
                onClick = { closeThen(onOpenCategories) },
            )
            DrawerItem(
                icon = SoftIcons.Palette,
                label = stringResource(R.string.drawer_customize),
                onClick = { closeThen(onOpenCustomize) },
            )
            DrawerItem(
                icon = SoftIcons.Stats,
                label = stringResource(R.string.drawer_stats),
                onClick = { closeThen(onOpenStats) },
            )
            DrawerItem(
                icon = SoftIcons.Flag,
                label = stringResource(R.string.drawer_goals),
                onClick = { closeThen(onOpenGoals) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DrawerGroupLabel(stringResource(R.string.drawer_group_preferences))
            DrawerItem(
                icon = SoftIcons.Settings,
                label = stringResource(R.string.drawer_settings),
                onClick = { closeThen(onOpenSettings) },
            )
            Spacer(modifier = Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun DrawerBrand() {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "My",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = LocalHighlight.current,
        )
        Text(
            text = "Life",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DrawerGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xs),
    )
}

@Composable
private fun DrawerItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Sizes.minTouchTarget)
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(Spacing.md))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true, widthDp = 320)
@Composable
private fun DrawerBodyPreview() {
    // ModalDrawerSheet 需要 DrawerState，预览只渲染条目部分。
    EfficiencyTheme {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            DrawerBrand()
            DrawerGroupLabel("浏览")
            DrawerItem(SoftIcons.Category, "分类") {}
            DrawerItem(SoftIcons.Palette, "自定义") {}
            DrawerItem(SoftIcons.Stats, "统计") {}
            DrawerItem(SoftIcons.Flag, "目标") {}
            HorizontalDivider()
            DrawerGroupLabel("偏好")
            DrawerItem(SoftIcons.Settings, "设置") {}
        }
    }
}
