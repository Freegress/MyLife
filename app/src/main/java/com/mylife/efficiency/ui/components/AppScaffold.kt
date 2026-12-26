package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing

/**
 * 全局侧边栏开关。
 *
 * 由 [com.mylife.efficiency.ui.navigation.EfficiencyNavHost] 注入；一级页面没有传
 * [AppScaffold.navigationIcon] 时，顶栏左侧自动出现 hamburger 按钮。
 * 用 CompositionLocal 而不是给每个页面加参数：页面本身不关心"侧边栏在哪实现"。
 */
val LocalDrawerOpener = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * 全应用统一的页面骨架（整个 App 只有这一处 [Scaffold]）。
 *
 * 它存在的核心目的是**修掉 bug-001**：由 [Scaffold] 统一消费状态栏 / 导航栏 / 底部栏的
 * WindowInsets，页面内容通过 content 拿到的 [PaddingValues] 内缩，
 * 不再有人手写 padding(top = 24.dp) 去猜状态栏高度。
 *
 * 顶栏改成参考 App 的结构（HabitNow / Life Companion 都是这一套）：
 * 左 = hamburger 或返回箭头，紧邻标题，右侧 actions；
 * 高度固定 [Sizes.topBarHeight]，不再用 Material 默认的 64dp——那一版在长标题下会换行。
 */
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = title,
                subtitle = subtitle,
                navigationIcon = navigationIcon ?: LocalDrawerOpener.current?.let { open ->
                    { DrawerMenuButton(onClick = open) }
                },
                actions = actions,
            )
        },
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        content = content,
    )
}

/** 顶栏：状态栏内缩 + 44dp 内容行。 */
@Composable
private fun AppTopBar(
    title: String,
    subtitle: String?,
    navigationIcon: @Composable (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.topBarHeight)
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigationIcon?.invoke()
            Column(Modifier.padding(start = 6.dp).weight(1f)) {
                if (subtitle != null) {
                    Text(subtitle, fontSize = 11.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = title,
                    fontSize = if (subtitle == null) 21.sp else 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.4).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
    }
}

private val TopBarIconSize = 22.dp

/**
 * 顶栏图标按钮的统一外观：44×44 热区，22dp 图标。
 * 参考 App 的所有顶栏图标（搜索、日历、帮助、筛选）都是这个尺寸，不做圆形底。
 */
@Composable
fun AppTopBarIcon(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    IconButton(onClick = onClick, modifier = modifier.size(Sizes.topBarIcon)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(TopBarIconSize),
            tint = tint,
        )
    }
}

/** 顶栏左侧 hamburger：玫瑰主色，与参考 App 一致。 */
@Composable
fun DrawerMenuButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(Sizes.topBarIcon)) {
        Box(
            modifier = Modifier.size(38.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SoftIcons.Menu,
                contentDescription = stringResource(R.string.open_drawer),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.background,
            )
        }
    }
}
