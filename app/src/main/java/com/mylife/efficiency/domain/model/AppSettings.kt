package com.mylife.efficiency.domain.model

import com.mylife.efficiency.domain.settings.ThemeMode
import java.time.DayOfWeek

/**
 * 应用偏好。只放"偏好"，不放业务记录——业务记录一律进 Room。
 */
data class AppSettings(
    /**
     * 默认亮色：视觉基准是参考 App HabitNow 的浅粉底 + 玫瑰主色，
     * 深色是备选而不是默认，否则首次安装看到的配色和参考 App 完全不同。
     */
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    /** 强调色种子的键名；null 表示沿用主题默认强调色（玫瑰）。 */
    val accentKey: String? = null,
    val startOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    /** 默认打开视图，阶段 5 起使用。 */
    val defaultHomeView: String = "home",
    /** 日历默认视图：day / week / month（CalendarView.key）。 */
    val defaultCalendarView: String = "week",
    /** 底部导航入口顺序，存 TabDestination 的 name。 */
    val tabOrder: List<String> = emptyList(),
    /** 一次专注的默认时长（分钟）。 */
    val focusMinutes: Int = 25,
    /** 专注结束后的休息时长（分钟）。 */
    val breakMinutes: Int = 5,
    /** 提醒总开关；关掉后所有模块都不再排闹钟。 */
    val remindersEnabled: Boolean = true,
    /** 任务截止提醒开关。 */
    val taskRemindersEnabled: Boolean = true,
    /** 日程提醒开关。 */
    val eventRemindersEnabled: Boolean = true,
    /** 习惯每日提醒开关。 */
    val habitRemindersEnabled: Boolean = true,
    /**
     * 首页模块顺序与可见性，存 HomeModule.key。
     *
     * 空列表 = 用默认顺序（见 HomeModule.defaultOrder）；
     * 列表里有谁就显示谁，顺序即列表顺序——隐藏就是把 key 去掉。
     */
    val homeModules: List<String> = emptyList(),
    /**
     * 工具页卡片顺序，存 ToolEntry 的 name。
     *
     * 空列表 = 用默认顺序（见 ToolEntry.defaultOrder）；
     * 长按拖拽会写入显式列表，之后新增的工具追加在末尾（解析时补进去）。
     */
    val toolsOrder: List<String> = emptyList(),
) {
    /** 专注/休息时长允许的范围，设置页与校验共用。 */
    companion object {
        const val MIN_FOCUS_MINUTES = 5
        const val MAX_FOCUS_MINUTES = 180
        const val MIN_BREAK_MINUTES = 1
        const val MAX_BREAK_MINUTES = 60
    }
}