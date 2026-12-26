package com.mylife.efficiency.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.mylife.efficiency.R

/**
 * 一级入口。
 *
 * 默认底部栏顺序（对齐参考 App HabitNow 的 Today / Habits / Tasks / Categories / Timer）：
 * **首页 > 习惯 > 任务 > 工具 > 专注**。
 *
 * 阶段 8 的结构变化（参考 HabitNow）：
 * - 日历并进首页（首页本身就是日历那一面），因此 [Calendar] 不再占底部栏位；
 * - 分类、自定义、统计、目标、设置全部移到左侧抽屉，[More] 也不再占底部栏位；
 * - 新增 [Tools] 页（参考 Life Companion 的 Tools 网格）。
 *
 * [inBottomBar] 决定是否参与底部栏：顺序与可见性仍由设置 `AppSettings.tabOrder` 决定
 * （[visibleTabs] 只解析 inBottomBar 的条目）。被隐藏的入口在"更多"页保留文字入口，
 * 保证任何功能都不会因为隐藏而失联。
 */
enum class TabDestination(
    val route: Any,
    val key: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val inBottomBar: Boolean = true,
) {
    Home(
        route = HomeRoute,
        key = "home",
        labelRes = R.string.tab_home,
        titleRes = R.string.screen_home,
        selectedIcon = TabIcons.home.active,
        unselectedIcon = TabIcons.home.idle,
    ),
    Habits(
        route = HabitsRoute,
        key = "habits",
        labelRes = R.string.tab_habits,
        titleRes = R.string.screen_habits,
        selectedIcon = TabIcons.habits.active,
        unselectedIcon = TabIcons.habits.idle,
    ),
    Tasks(
        route = TasksRoute,
        key = "tasks",
        labelRes = R.string.tab_tasks,
        titleRes = R.string.screen_tasks,
        selectedIcon = TabIcons.tasks.active,
        unselectedIcon = TabIcons.tasks.idle,
    ),
    Tools(
        route = ToolsRoute,
        key = "tools",
        labelRes = R.string.tab_tools,
        titleRes = R.string.screen_tools,
        selectedIcon = TabIcons.tools.active,
        unselectedIcon = TabIcons.tools.idle,
    ),
    Focus(
        route = FocusRoute,
        key = "focus",
        labelRes = R.string.tab_focus,
        titleRes = R.string.screen_focus,
        selectedIcon = TabIcons.focus.active,
        unselectedIcon = TabIcons.focus.idle,
    ),
    Calendar(
        route = CalendarRoute,
        key = "calendar",
        labelRes = R.string.tab_calendar,
        titleRes = R.string.screen_calendar,
        selectedIcon = Icons.Filled.DateRange,
        unselectedIcon = Icons.Outlined.DateRange,
        inBottomBar = false,
    ),
    More(
        route = MoreRoute,
        key = "more",
        // 参考 App 把设置收进抽屉，所以这一项现在只作为"设置"页存在，标题也用设置。
        labelRes = R.string.drawer_settings,
        titleRes = R.string.drawer_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        inBottomBar = false,
    ),
    ;

    companion object {

        /** 底部栏候选入口（按枚举顺序）。 */
        val bottomBarTabs: List<TabDestination> = entries.filter { it.inBottomBar }

        /** 「首页」永远出现在底部栏：它是返回主界面与日期的唯一稳定入口。 */
        val alwaysVisible: TabDestination = Home

        /**
         * 把设置里存的键列表解析成实际要显示的入口。
         *
         * 规则集中在这里，避免界面与设置页各算一遍：
         * - 未设置（空列表）→ 全部入口，按枚举默认顺序；
         * - 只认 [bottomBarTabs] 里的键（日历/更多不参与）；
         * - 未知键忽略，重复键只留第一次；
         * - 「首页」始终排在最前；
         * - 解析结果为空（用户把其他入口全关了）时回退到默认顺序。
         */
        fun visibleTabs(stored: List<String>): List<TabDestination> {
            val candidates = bottomBarTabs
            if (stored.isEmpty()) return candidates

            val picked = buildList {
                stored.forEach { key ->
                    val tab = candidates.firstOrNull { it.key == key } ?: return@forEach
                    if (tab == alwaysVisible) return@forEach
                    if (any { it == tab }) return@forEach
                    add(tab)
                }
            }
            if (picked.isEmpty()) return candidates
            return listOf(alwaysVisible) + picked
        }

        /** 被用户隐藏的一级入口（设置页与"更多"页的补救入口用它算）。 */
        fun hiddenTabs(stored: List<String>): List<TabDestination> {
            val visible = visibleTabs(stored).toSet()
            return bottomBarTabs.filterNot { it in visible }
        }

        /**
         * 勾选/取消某个入口，返回要写回设置的新列表。
         *
         * 空列表写回默认（= 全开）是错的：用户刚关掉一个入口，如果写回空列表，
         * 读取侧会把它解释成"没设置过 → 全开"，于是开关会自己弹回去。
         * 所以这里永远写回**显式的可见列表**。
         */
        fun withVisibility(
            stored: List<String>,
            tab: TabDestination,
            visible: Boolean,
        ): List<String> {
            if (tab == alwaysVisible || !tab.inBottomBar) return visibleTabs(stored).map { it.key }
            val current = visibleTabs(stored).filterNot { it == alwaysVisible }.toMutableList()
            if (visible) {
                if (current.none { it == tab }) current.add(bottomBarTabs.indexOf(tab), tab)
            } else {
                current.remove(tab)
            }
            return current.map { it.key }
        }

        /** 上移/下移某个入口（「首页」固定在首位，不参与排序）。 */
        fun moved(stored: List<String>, tab: TabDestination, delta: Int): List<String> {
            if (tab == alwaysVisible || !tab.inBottomBar) return visibleTabs(stored).map { it.key }
            val current = visibleTabs(stored).filterNot { it == alwaysVisible }.toMutableList()
            val from = current.indexOf(tab)
            if (from < 0) return visibleTabs(stored).map { it.key }
            val to = (from + delta).coerceIn(0, current.lastIndex)
            if (from == to) return visibleTabs(stored).map { it.key }
            current.removeAt(from)
            current.add(to, tab)
            return current.map { it.key }
        }
    }
}
