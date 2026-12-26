package com.mylife.efficiency.ui.screens.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.theme.AccentPalette
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing

/**
 * 自定义页（参考 HabitNow 的 Customize）。
 *
 * 抽屉里单独开一页而不是塞回设置页：参考 App 把"换皮肤"做成一等入口，
 * 因为它是高频调整项；设置页则偏向"改一次就不动"的开关（提醒、权限、版本）。
 *
 * 与设置页的重叠是有意的：主题/强调色在两处都能改，写入的是同一份设置，
 * 不维护两套状态。
 */
@Composable
fun CustomizeScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    accentKey: String?,
    onAccentChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenHorizontal),
    ) {
        // 长短说明都收进标题右侧的问号：页面上只留控件本身，不再有一行灰字。
        SectionHeader(
            title = stringResource(R.string.customize_theme),
            hint = stringResource(R.string.customize_theme_hint),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ThemePill(
                label = stringResource(R.string.customize_theme_light),
                selected = themeMode == ThemeMode.LIGHT,
                onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
            )
            ThemePill(
                label = stringResource(R.string.customize_theme_dark),
                selected = themeMode == ThemeMode.DARK,
                onClick = { onThemeModeChange(ThemeMode.DARK) },
                modifier = Modifier.weight(1f),
            )
            ThemePill(
                label = stringResource(R.string.customize_theme_system),
                selected = themeMode == ThemeMode.SYSTEM,
                onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader(
            title = stringResource(R.string.customize_accent),
            hint = stringResource(R.string.customize_accent_hint),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            items(AccentPalette.all, key = { it.key }) { seed ->
                AccentDot(
                    color = androidx.compose.ui.graphics.Color(seed.argb),
                    label = stringResource(seed.labelRes),
                    selected = (accentKey ?: AccentPalette.fallback.key) == seed.key,
                    onClick = { onAccentChange(seed.key) },
                )
            }
        }
    }
}

@Composable
private fun ThemePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(Sizes.pillRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .then(
                if (selected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun AccentDot(
    color: androidx.compose.ui.graphics.Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(Sizes.minTouchTarget)
                .clip(CircleShape)
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        androidx.compose.ui.graphics.Color.Transparent
                    },
                    shape = CircleShape,
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(color)
                .clickable(onClick = onClick),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun CustomizePreview() {
    EfficiencyTheme {
        CustomizeScreen(
            themeMode = ThemeMode.LIGHT,
            onThemeModeChange = {},
            accentKey = null,
            onAccentChange = {},
        )
    }
}