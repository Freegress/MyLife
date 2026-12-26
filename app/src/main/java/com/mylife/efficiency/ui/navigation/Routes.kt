package com.mylife.efficiency.ui.navigation

import kotlinx.serialization.Serializable

/*
 * 类型安全路由（Navigation Compose 2.8+）。
 * 用 @Serializable 而不是字符串 "home" / "tasks"，
 * 好处是拼错路由名会编译失败，而不是运行时白屏。
 *
 * 阶段 3 起加入带参数的路由：编辑任务需要 taskId。
 * 新建与编辑拆成两个路由，避免用 0 当"新建"哨兵值。
 */

@Serializable
data object HomeRoute

@Serializable
data object CalendarRoute

@Serializable
data object TasksRoute

@Serializable
data object HabitsRoute

@Serializable
data object FocusRoute

@Serializable
data object MoreRoute

/** 工具页：参考 Life Companion 的 Tools 网格（阶段 8 新增）。 */
@Serializable
data object ToolsRoute

/** 自定义（Customize）：图标风格、强调色、主题，参考 HabitNow 的 Customize 页。 */
@Serializable
data object CustomizeRoute

/** 定时提醒（每隔一段时间提醒一次，如喝水、远眺）。 */
@Serializable
data object IntervalRoute

@Serializable
data object QuadrantsRoute

@Serializable
data object AnniversariesRoute

/** 新建任务。 */
@Serializable
data class TaskNewRoute(val priorityRank: Int = 2, val date: Long? = null)

/** 编辑既有任务。 */
@Serializable
data class TaskEditRoute(val taskId: Long)

/** 分类管理。 */
@Serializable
data object CategoriesRoute

/** 新建习惯。 */
@Serializable
data object HabitNewRoute

/** 习惯详情：统计 + 日历热力图 + 按日补记。 */
@Serializable
data class HabitDetailRoute(val habitId: Long)

/** 编辑既有习惯。 */
@Serializable
data class HabitEditRoute(val habitId: Long)
/** 新建日程。带默认起点（点 FAB 或在某个时刻上点出来的那一刻）。 */
@Serializable
data class EventNewRoute(val startMillis: Long)

/** 编辑既有日程。 */
@Serializable
data class EventEditRoute(val eventId: Long)
/** 目标列表（更多页入口）。 */
@Serializable
data object GoalsRoute

/** 统计页（更多页入口）。 */
@Serializable
data object StatsRoute

/** 新建目标。 */
@Serializable
data object GoalNewRoute

/** 目标详情：进度、口径、关联数据。 */
@Serializable
data class GoalDetailRoute(val goalId: Long)

/** 编辑既有目标。 */
@Serializable
data class GoalEditRoute(val goalId: Long)
