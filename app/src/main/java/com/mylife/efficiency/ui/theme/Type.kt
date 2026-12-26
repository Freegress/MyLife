package com.mylife.efficiency.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 排版：沿用 Material 3 的系统字体（不内置字体文件，避免额外 300KB+ 与中文覆盖问题），
 * 只调整字号与字重，向参考 App 的"大标题 + 20sp 列表主标题"节奏靠拢。
 */
private val default = Typography()

val AppTypography = Typography(
    displaySmall = default.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = default.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = default.headlineSmall.copy(fontWeight = FontWeight.Bold),
    // 一级页面标题（"Today" / "Habits" 那一行）
    titleLarge = default.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Medium),
    // 列表行主标题
    titleMedium = default.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
    titleSmall = default.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = default.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = default.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = default.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = default.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = default.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = default.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
)

/** 数字/星期等需要等宽的场景（阶段 3 的统计卡片会用）。 */
val NumericTextStyle: TextStyle = default.titleLarge.copy(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
)
