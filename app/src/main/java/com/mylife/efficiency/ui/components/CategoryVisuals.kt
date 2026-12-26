package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mylife.efficiency.domain.model.CategoryIconKeys
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.ui.theme.Spacing

/** 兼容已保存的分类图标键，未知键回落到星形。 */
object CategoryIcons {

    private val map: Map<String, ImageVector> = mapOf(
        CategoryIconKeys.STAR to SoftIcons.Star,
        CategoryIconKeys.HEART to SoftIcons.Heart,
        CategoryIconKeys.HOME to SoftIcons.Home,
        CategoryIconKeys.BUILD to SoftIcons.Build,
        CategoryIconKeys.CART to SoftIcons.Cart,
        CategoryIconKeys.PERSON to SoftIcons.Person,
        CategoryIconKeys.PLACE to SoftIcons.Place,
        CategoryIconKeys.MAIL to SoftIcons.Mail,
        CategoryIconKeys.CALL to SoftIcons.Call,
        CategoryIconKeys.CALENDAR to SoftIcons.Calendar,
        CategoryIconKeys.BELL to SoftIcons.Bell,
        CategoryIconKeys.LIST to SoftIcons.List,
    )

    fun of(iconKey: String): ImageVector = map[iconKey] ?: SoftIcons.Star
}

/** 分类色点 + 图标，列表和选择器共用，保证"同一个分类到处长得一样"。 */
@Composable
fun CategoryAvatar(
    colorArgb: Long,
    iconKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    iconSize: Dp = 16.dp,
) {
    val color = Color(colorArgb)
    Box(
        modifier = modifier
            .size(size)
            .background(color = color.copy(alpha = 0.22f), shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CategoryIcons.of(iconKey),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * 图标选择器（6 列）。分类编辑与习惯编辑共用同一套图标键，
 * 这样"工作"和"背单词"可以选到同一个图标，视觉语言统一。
 */
@Composable
fun CategoryIconPicker(
    selected: String,
    color: Long,
    onSelect: (String) -> Unit,
) {
    val keys = CategoryIconKeys.all
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        keys.chunked(6).forEach { rowKeys ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rowKeys.forEach { key ->
                    val isSelected = key == selected
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = if (isSelected) {
                                    Color(color).copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                shape = MaterialTheme.shapes.small,
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) Color(color) else MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.small,
                            )
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CategoryIcons.of(key),
                            contentDescription = null,
                            tint = if (isSelected) Color(color) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 色板（8 列）。选中态用描边 + 内点双重标记，不只靠颜色深浅。 */
@Composable
fun CategoryColorPicker(
    selected: Long,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        CategoryPalette.all.chunked(8).forEach { rowColors ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rowColors.forEach { value ->
                    val isSelected = value == selected
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color(value), CircleShape)
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable { onSelect(value) },
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                                    .align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }
    }
}
