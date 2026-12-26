package com.mylife.efficiency.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 语义色：Material 的 colorScheme 里没有"打卡成功""任务标签""习惯标签"这类角色，
 * 但它们必须在明暗两套主题下都可读，所以由 [EfficiencyTheme] 统一注入，
 * 页面只写 `AppSemantics.taskTagContainer`，不再自己 `if (isDark)` 判断。
 */
class AppSemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val taskTag: Color,
    val taskTagContainer: Color,
    val habitTag: Color,
    val habitTagContainer: Color,
)

internal val LightSemanticColors = AppSemanticColors(
    success = SemanticSuccessLight,
    successContainer = SemanticSuccessContainerLight,
    onSuccessContainer = SemanticSuccessLight,
    taskTag = SemanticTaskTagLight,
    taskTagContainer = SemanticTaskTagContainerLight,
    habitTag = SemanticHabitTagLight,
    habitTagContainer = SemanticHabitTagContainerLight,
)

internal val DarkSemanticColors = AppSemanticColors(
    success = SemanticSuccessDark,
    successContainer = SemanticSuccessContainerDark,
    onSuccessContainer = SemanticSuccessDark,
    taskTag = SemanticTaskTagDark,
    taskTagContainer = SemanticTaskTagContainerDark,
    habitTag = SemanticHabitTagDark,
    habitTagContainer = SemanticHabitTagContainerDark,
)

internal val LocalAppSemanticColors = staticCompositionLocalOf { LightSemanticColors }

/** 语义色的唯一取用入口。 */
object AppSemantics {
    val colors: AppSemanticColors
        @Composable @ReadOnlyComposable
        get() = LocalAppSemanticColors.current
}