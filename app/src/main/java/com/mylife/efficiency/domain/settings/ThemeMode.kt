package com.mylife.efficiency.domain.settings

/**
 * 主题模式。
 *
 * 注意：阶段 1 只在内存里保存，重启 App 会恢复到 [DARK]。
 * 阶段 2 接入 DataStore 后由 [com.mylife.efficiency.data.settings.ThemePreferences] 持久化。
 */
enum class ThemeMode {
    /** 跟随系统深色设置。 */
    SYSTEM,

    /** 强制浅色。 */
    LIGHT,

    /** 强制深色。产品默认。 */
    DARK,
}
