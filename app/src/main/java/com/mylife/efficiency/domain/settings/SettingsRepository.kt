package com.mylife.efficiency.domain.settings

import com.mylife.efficiency.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

/**
 * 应用偏好仓库。偏好进 DataStore，业务记录进 Room，两者不混用（见 ADR-016）。
 *
 * 读取侧永远给完整快照 [AppSettings]，缺省项由实现层补默认值——
 * 这样新增一个偏好项不会让所有读取方都要处理"可能不存在"。
 */
interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setAccentKey(key: String?)

    suspend fun setStartOfWeek(day: DayOfWeek)

    suspend fun setDefaultHomeView(view: String)

    /** 日历默认视图，取值 day / week / month。 */
    suspend fun setDefaultCalendarView(view: String)

    suspend fun setTabOrder(order: List<String>)

    /** 一次专注的默认时长（分钟）。 */
    suspend fun setFocusMinutes(minutes: Int)

    /** 休息时长（分钟）。 */
    suspend fun setBreakMinutes(minutes: Int)

    /** 提醒总开关。 */
    suspend fun setRemindersEnabled(enabled: Boolean)

    suspend fun setTaskRemindersEnabled(enabled: Boolean)

    suspend fun setEventRemindersEnabled(enabled: Boolean)

    suspend fun setHabitRemindersEnabled(enabled: Boolean)

    /** 首页模块顺序与可见性（HomeModule.key 列表）。 */
    suspend fun setHomeModules(modules: List<String>)

    /** 工具页卡片顺序（ToolEntry.name 列表）；空列表 = 恢复默认顺序。 */
    suspend fun setToolsOrder(order: List<String>)

    /** 恢复默认布局：清空 tabOrder 与 homeModules，回到内置顺序。 */
    suspend fun resetLayout()
}
