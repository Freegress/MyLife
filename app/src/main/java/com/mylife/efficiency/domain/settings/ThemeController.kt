package com.mylife.efficiency.domain.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 主题状态的唯一来源，背后是 DataStore（阶段 2 起持久化，bug-003 已关闭）。
 *
 * UI 只读 [mode] / [accentKey]、只调 [setMode] / [setAccent]，不持有副本；
 * 写入是异步的，两个 StateFlow 会跟着 DataStore 的 Flow 一起更新。
 *
 * 阶段 7 加 [accentKey]：null 表示"用内置主色"，与 [com.mylife.efficiency.ui.theme.AccentPalette]
 * 的种子键一一对应。这个值是 String 而不是颜色对象，避免在领域层依赖 Compose。
 */
class ThemeController(
    private val repository: SettingsRepository,
    private val scope: CoroutineScope,
    fallback: ThemeMode = ThemeMode.DARK,
) {

    /**
     * 首帧用 [fallback]（产品默认深色），DataStore 首次读盘完成后自动切到用户选择。
     * 因此冷启动可能有一帧深色，见 KNOWN_ISSUES 的 bug-003 备注。
     */
    val mode: StateFlow<ThemeMode> = repository.settings
        .map { it.themeMode }
        .stateIn(scope, SharingStarted.Eagerly, fallback)

    /** 首帧为 null（内置主色），避免深色启动时先闪一帧别的颜色。 */
    val accentKey: StateFlow<String?> = repository.settings
        .map { it.accentKey }
        .stateIn(scope, SharingStarted.Eagerly, null)

    fun setMode(mode: ThemeMode) {
        scope.launch { repository.setThemeMode(mode) }
    }

    fun setAccent(key: String?) {
        scope.launch { repository.setAccentKey(key) }
    }
}