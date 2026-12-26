package com.mylife.efficiency.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 圆角：对齐参考 App 的"大圆角卡片 + 小圆角图标格"体系。
 * 卡片/列表容器用 [Shapes.medium]，按钮与药丸用 [Shapes.extraLarge]，
 * 图标格用 [Shapes.small]，避免出现"每个元素圆角都不一样"的廉价感。
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)