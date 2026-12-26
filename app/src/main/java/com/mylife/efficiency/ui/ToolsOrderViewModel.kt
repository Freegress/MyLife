package com.mylife.efficiency.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.domain.settings.SettingsRepository
import com.mylife.efficiency.ui.screens.tools.ToolEntry
import com.mylife.efficiency.ui.screens.tools.ToolOrder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 工具页的卡片顺序。
 *
 * 放在 ui 根包而不是 ui/screens/tools 里：顺序的**存储**属于偏好（DataStore + AppSettings），
 * 而 screens/tools 只负责画和拖；这层薄适配器由 Lead 独占，避免页面改动碰到偏好契约。
 *
 * 顺序解析本身是纯函数 [ToolOrder.resolveOrder]，脏数据（老版本留下的名字、被删掉工具的名字）
 * 都在那里被吸收掉，这里只做 Flow 包装与写入。
 */
class ToolsOrderViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val entries: StateFlow<List<ToolEntry>> = settingsRepository.settings
        .map { settings -> ToolOrder.resolveOrder(settings.toolsOrder) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ToolOrder.defaultOrder,
        )

    /** 拖拽松手后落盘；写入的是名字列表，见 [ToolOrder.keysOf]。 */
    fun reorder(order: List<ToolEntry>) {
        val keys = ToolOrder.keysOf(order)
        if (keys == ToolOrder.keysOf(entries.value)) return
        viewModelScope.launch { settingsRepository.setToolsOrder(keys) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}