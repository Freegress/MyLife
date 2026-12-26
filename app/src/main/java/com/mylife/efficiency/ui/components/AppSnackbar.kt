package com.mylife.efficiency.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 全应用唯一的 Snackbar 宿主（由 EfficiencyNavHost 提供）。
 *
 * 为什么要有它：阶段 3 的操作（完成、删除、保存）都是"点完立刻生效"的，
 * 用户需要一个不打断的确认信号。弹窗太重（要多点一次），Toast 又不在
 * Material 3 语义里、没法带"撤销"按钮，所以统一用 Snackbar。
 *
 * 取不到宿主时是 null（例如 @Preview 里没有 NavHost），页面必须判空后跳过，
 * 预览才不会崩。
 */
val LocalSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }

/** 纯提示：只报一句结果，短时长，不打扰。 */
suspend fun SnackbarHostState.showMessage(message: String) {
    // 上一条还没消失就先收掉，避免快速连点时排队排到几秒后。
    currentSnackbarData?.dismiss()
    showSnackbar(message = message, duration = SnackbarDuration.Short)
}

/**
 * 可撤销提示：只有用户点了 [actionLabel] 才执行 [onUndo]。
 *
 * 用于"完成 / 删除"这类一步就能做错的操作——撤销比二次确认更顺，
 * 确认框留给真正不可挽回的动作（分类删除、任务删除的确认框仍然保留）。
 */
suspend fun SnackbarHostState.showUndoable(
    message: String,
    actionLabel: String,
    onUndo: () -> Unit,
) {
    currentSnackbarData?.dismiss()
    val result = showSnackbar(
        message = message,
        actionLabel = actionLabel,
        duration = SnackbarDuration.Long,
    )
    if (result == SnackbarResult.ActionPerformed) onUndo()
}