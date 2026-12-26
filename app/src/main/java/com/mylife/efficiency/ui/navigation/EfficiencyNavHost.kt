package com.mylife.efficiency.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.ToolsOrderViewModel
import com.mylife.efficiency.domain.model.Priority
import java.time.LocalDate
import com.mylife.efficiency.ui.components.AppDrawer
import com.mylife.efficiency.ui.components.AppInfoHint
import com.mylife.efficiency.ui.components.AppScaffold
import com.mylife.efficiency.ui.components.AppTopBarIcon
import com.mylife.efficiency.ui.components.LocalDrawerOpener
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.screens.calendar.CalendarScreen
import com.mylife.efficiency.ui.screens.calendar.EventEditorScreen
import com.mylife.efficiency.ui.screens.categories.CategoryListScreen
import com.mylife.efficiency.ui.screens.customize.CustomizeScreen
import com.mylife.efficiency.ui.screens.focus.FocusScreen
import com.mylife.efficiency.ui.screens.focus.FocusViewModel
import com.mylife.efficiency.ui.screens.goals.GoalDetailScreen
import com.mylife.efficiency.ui.screens.goals.GoalEditorScreen
import com.mylife.efficiency.ui.screens.goals.GoalListScreen
import com.mylife.efficiency.ui.screens.habits.HabitDetailScreen
import com.mylife.efficiency.ui.screens.habits.HabitEditorScreen
import com.mylife.efficiency.ui.screens.habits.HabitListScreen
import com.mylife.efficiency.ui.screens.home.HomeScreen
import com.mylife.efficiency.ui.screens.home.greetingFor
import com.mylife.efficiency.ui.screens.intervals.IntervalListScreen
import com.mylife.efficiency.ui.screens.more.MoreScreen
import com.mylife.efficiency.ui.screens.stats.StatsScreen
import com.mylife.efficiency.ui.screens.tasks.TaskEditorScreen
import com.mylife.efficiency.ui.screens.tasks.TaskListScreen
import com.mylife.efficiency.ui.screens.tools.PlannerViewModel
import com.mylife.efficiency.ui.screens.tools.QuadrantsScreen
import com.mylife.efficiency.ui.screens.tools.AnniversariesScreen
import com.mylife.efficiency.ui.screens.tools.ToolEntry
import com.mylife.efficiency.ui.screens.tools.ToolsScreen
import java.time.Instant
import kotlinx.coroutines.launch

/**
 * 应用导航宿主：抽屉 + 底部栏 + 标题栏 + 一级页面 + 二级页面。
 *
 * 阶段 8 的结构（参考 HabitNow）：
 * - 左侧抽屉 [AppDrawer] 承载 分类 / 自定义 / 统计 / 目标 / 设置；
 * - 底部栏 5 项 首页 / 习惯 / 任务 / 工具 / 专注，隐藏与排序由设置里的 `tabOrder` 决定；
 * - 抽屉的打开动作通过 [LocalDrawerOpener] 下发给顶栏，页面自己不持有抽屉状态。
 *
 * 返回栈策略（验收要求"返回栈正确"）：
 * - 切换一级页面时 popUpTo(startDestination) { saveState = true } + restoreState = true，
 *   所以按返回键会回到"首页"而不会先回退到中间点过的每一个 tab；
 * - launchSingleTop = true 防止重复点同一个 tab 把栈堆起来；
 * - 二级页面走普通 navigate，返回键正常回到来源页，标题栏换返回箭头，
 *   底部栏在二级页面隐藏（避免"底部 tab + 返回箭头"同时存在导致返回语义混乱）。
 */
@Composable
fun EfficiencyNavHost(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onRequestCalendarFocus: (Instant) -> Unit,
    accentKey: String? = null,
    onAccentChange: (String?) -> Unit = {},
    tabOrder: List<String> = emptyList(),
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    // 切换标签时仍由同一个计时器负责到点结算，冷启动即恢复。
    val focusTimer: FocusViewModel = viewModel(factory = AppViewModelFactory.factory)
    val backStackEntry by navController.currentBackStackEntryAsState()
    // 浮层拥有独立的编辑状态，背景保留原页面的标题、内容和导航选中态。
    val top = backStackEntry?.destination
    val destination = if (top != null &&
        (top.hasRoute(TaskNewRoute::class) || top.hasRoute(TaskEditRoute::class) ||
            top.hasRoute(HabitNewRoute::class) || top.hasRoute(HabitEditRoute::class))
    ) navController.previousBackStackEntry?.destination else top

    val currentTab = TabDestination.entries.firstOrNull { tab ->
        destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }
    // 日历与设置虽然还是一级路由，但已不在底栏上：它们要按二级页呈现，
    // 否则会出现"底栏一项都没选中"的怪状态，也没有返回路径。
    val isDetail = destination != null && (currentTab == null || !currentTab.inBottomBar)
    val visibleTabs = remember(tabOrder) { TabDestination.visibleTabs(tabOrder) }

    // 整个应用共用一个 Snackbar 宿主：二级页面保存后立刻返回，提示仍然留在屏幕上。
    val snackbarHostState = remember { SnackbarHostState() }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val context = LocalContext.current
    val now = java.time.LocalDateTime.now()
    val today = now.toLocalDate()
    var creationOpen by rememberSaveable { mutableStateOf(false) }
    val isHome = currentTab == TabDestination.Home

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        gesturesEnabled = !isDetail,
        drawerContent = {
            AppDrawer(
                drawerState = drawerState,
                today = today,
                onOpenCategories = { navController.navigate(CategoriesRoute) },
                onOpenCustomize = { navController.navigate(CustomizeRoute) },
                onOpenStats = { navController.navigate(StatsRoute) },
                onOpenGoals = { navController.navigate(GoalsRoute) },
                // 设置仍然是「更多」页（阶段 7 的四块设置都在那里），只是入口搬到抽屉。
                onOpenSettings = { navController.navigateToTab(TabDestination.More) },
            )
        },
    ) {
        CompositionLocalProvider(
            LocalSnackbarHost provides snackbarHostState,
            LocalDrawerOpener provides openDrawer,
        ) {
            AppScaffold(
                title = if (isDetail) {
                    stringResource(detailTitleRes(destination))
                } else if (isHome) {
                    stringResource(R.string.app_name)
                } else {
                    stringResource((currentTab ?: TabDestination.Home).titleRes)
                },
                subtitle = if (isHome) greetingFor(now.hour) else null,
                navigationIcon = if (isDetail) {
                    {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = SoftIcons.Back,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                } else {
                    null
                },
                actions = {
                    if (isHome) {
                        AppTopBarIcon(SoftIcons.Calendar, stringResource(R.string.tab_calendar), {
                            navController.navigate(CalendarRoute)
                        })
                        AppTopBarIcon(SoftIcons.Bell, stringResource(R.string.screen_interval), {
                            navController.navigate(IntervalRoute)
                        })
                    } else if (currentTab == TabDestination.Habits || currentTab == TabDestination.Tasks || currentTab == TabDestination.Focus) {
                        AppTopBarIcon(SoftIcons.Stats, stringResource(R.string.stats_title), {
                            navController.navigate(StatsRoute)
                        })
                    } else if (!isDetail && currentTab == TabDestination.Tools) {
                        AppInfoHint(text = stringResource(R.string.tools_reorder_hint))
                    }
                },
                bottomBar = {
                    if (!isDetail) {
                        EfficiencyBottomBar(
                            current = currentTab ?: TabDestination.Home,
                            onSelect = navController::navigateToTab,
                            tabs = visibleTabs,
                            onAction = {
                                when (currentTab) {
                                    TabDestination.Tasks -> navController.navigate(TaskNewRoute())
                                    TabDestination.Habits -> navController.navigate(HabitNewRoute)
                                    TabDestination.Tools, TabDestination.Focus -> navController.navigate(MoreRoute)
                                    else -> creationOpen = true
                                }
                            },
                        )
                    }
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            creationOpen = creationOpen,
                            onOpenAnniversaries = { navController.navigate(AnniversariesRoute) },
                            onDismissCreate = { creationOpen = false },
                            onCreateHabit = { navController.navigate(HabitNewRoute) },
                            onCreateEvent = { navController.navigate(EventNewRoute(it.toEpochMilli())) },
                            onCreateTask = { navController.navigate(TaskNewRoute(date = it?.toEpochDay())) },
                            onOpenTask = { taskId -> navController.navigate(TaskEditRoute(taskId)) },
                            onOpenHabit = { habitId -> navController.navigate(HabitDetailRoute(habitId)) },
                            onOpenEvent = { eventId -> navController.navigate(EventEditRoute(eventId)) },
                        )
                    }
                    composable<CalendarRoute> {
                        CalendarScreen(
                            onOpenEvent = { eventId -> navController.navigate(EventEditRoute(eventId)) },
                            onCreateEvent = { start -> navController.navigate(EventNewRoute(start.toEpochMilli())) },
                            onOpenTask = { taskId -> navController.navigate(TaskEditRoute(taskId)) },
                        )
                    }
                    composable<TasksRoute> {
                        TaskListScreen(
                            onCreateTask = { navController.navigate(TaskNewRoute()) },
                            onOpenTask = { taskId -> navController.navigate(TaskEditRoute(taskId)) },
                        )
                    }
                    composable<HabitsRoute> {
                        HabitListScreen(
                            onOpenHabit = { habitId -> navController.navigate(HabitDetailRoute(habitId)) },
                            onCreateHabit = { navController.navigate(HabitNewRoute) },
                        )
                    }
                    composable<ToolsRoute> {
                        val toolsOrderViewModel: ToolsOrderViewModel = viewModel(
                            factory = AppViewModelFactory.factory,
                        )
                        val toolEntries by toolsOrderViewModel.entries.collectAsStateWithLifecycle()
                        val planner: PlannerViewModel = viewModel(factory = AppViewModelFactory.factory)
                        val quadrants by planner.quadrants.collectAsStateWithLifecycle()
                        val dates by planner.dates.collectAsStateWithLifecycle()
                        ToolsScreen(
                            pendingCount = quadrants.values.sumOf { it.size },
                            nextAnniversary = dates.remaining,
                            onOpen = { entry ->
                                when (entry) {
                                    ToolEntry.Calendar -> navController.navigate(CalendarRoute)
                                    ToolEntry.Quadrants -> navController.navigate(QuadrantsRoute)
                                    ToolEntry.Anniversaries -> navController.navigate(AnniversariesRoute)
                                    ToolEntry.Interval -> navController.navigate(IntervalRoute)
                                    // 参考 App 有、本项目还没做的工具：明确提示，不跳假页面。
                                    ToolEntry.Notes, ToolEntry.Calculator -> scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.tools_coming_soon),
                                        )
                                    }
                                }
                            },
                            entries = toolEntries,
                            onOpenStats = { navController.navigate(StatsRoute) },
                            onOpenGoals = { navController.navigate(GoalsRoute) },
                            onOpenCategories = { navController.navigate(CategoriesRoute) },
                            onReorder = toolsOrderViewModel::reorder,
                        )
                    }
                    composable<QuadrantsRoute> {
                        QuadrantsScreen(
                            onCreate = { navController.navigate(TaskNewRoute(priorityRank = it.rank)) },
                            onOpen = { navController.navigate(TaskEditRoute(it)) },
                        )
                    }
                    composable<AnniversariesRoute> { AnniversariesScreen() }
                    composable<IntervalRoute> {
                        IntervalListScreen(
                            viewModel = viewModel(factory = AppViewModelFactory.factory),
                        )
                    }
                    composable<CustomizeRoute> {
                        CustomizeScreen(
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            accentKey = accentKey,
                            onAccentChange = onAccentChange,
                        )
                    }
                    composable<MoreRoute> {
                        MoreScreen(
                            onOpenCustomize = { navController.navigate(CustomizeRoute) },
                            onOpenCategories = { navController.navigate(CategoriesRoute) },
                            onOpenGoals = { navController.navigate(GoalsRoute) },
                            onOpenStats = { navController.navigate(StatsRoute) },
                            onOpenTab = navController::navigateToTab,
                        )
                    }
                    composable<FocusRoute> {
                        FocusScreen(viewModel = focusTimer)
                    }

                    dialog<TaskNewRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) { entry ->
                        val route = entry.toRoute<TaskNewRoute>()
                        TaskEditorScreen(
                            taskId = 0L,
                            viewModel = viewModel(factory = AppViewModelFactory.taskEditor(
                                0L, Priority.fromRank(route.priorityRank), route.date?.let(LocalDate::ofEpochDay),
                            )),
                            onBack = { navController.popBackStack() },
                            onOpenInCalendar = { start ->
                                onRequestCalendarFocus(start)
                                navController.navigateToTab(TabDestination.Calendar)
                            },
                        )
                    }
                    dialog<TaskEditRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) { entry ->
                        val route = entry.toRoute<TaskEditRoute>()
                        TaskEditorScreen(
                            taskId = route.taskId,
                            onBack = { navController.popBackStack() },
                            onOpenInCalendar = { start ->
                                onRequestCalendarFocus(start)
                                navController.navigateToTab(TabDestination.Calendar)
                            },
                        )
                    }
                    composable<CategoriesRoute> {
                        CategoryListScreen()
                    }

                    dialog<HabitNewRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) {
                        HabitEditorScreen(
                            habitId = 0L,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<HabitDetailRoute> { entry ->
                        val route = entry.toRoute<HabitDetailRoute>()
                        HabitDetailScreen(
                            habitId = route.habitId,
                            onBack = { navController.popBackStack() },
                            onEdit = { habitId -> navController.navigate(HabitEditRoute(habitId)) },
                        )
                    }
                    dialog<HabitEditRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false)) { entry ->
                        val route = entry.toRoute<HabitEditRoute>()
                        HabitEditorScreen(
                            habitId = route.habitId,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<EventNewRoute> { entry ->
                        val route = entry.toRoute<EventNewRoute>()
                        EventEditorScreen(
                            eventId = 0L,
                            initialStartMillis = route.startMillis,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<EventEditRoute> { entry ->
                        val route = entry.toRoute<EventEditRoute>()
                        EventEditorScreen(
                            eventId = route.eventId,
                            initialStartMillis = 0L,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<GoalsRoute> {
                        GoalListScreen(
                            onOpenGoal = { goalId -> navController.navigate(GoalDetailRoute(goalId)) },
                            onCreateGoal = { navController.navigate(GoalNewRoute) },
                        )
                    }
                    composable<StatsRoute> {
                        StatsScreen()
                    }
                    composable<GoalNewRoute> {
                        GoalEditorScreen(
                            goalId = 0L,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<GoalDetailRoute> { entry ->
                        val route = entry.toRoute<GoalDetailRoute>()
                        GoalDetailScreen(
                            goalId = route.goalId,
                            onBack = { navController.popBackStack() },
                            onEdit = { goalId -> navController.navigate(GoalEditRoute(goalId)) },
                        )
                    }
                    composable<GoalEditRoute> { entry ->
                        val route = entry.toRoute<GoalEditRoute>()
                        GoalEditorScreen(
                            goalId = route.goalId,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
                BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
            }
        }
    }
}

private fun detailTitleRes(destination: androidx.navigation.NavDestination): Int = when {
    destination.hasRoute(TaskNewRoute::class) -> R.string.task_new_title
    destination.hasRoute(TaskEditRoute::class) -> R.string.task_edit_title
    destination.hasRoute(CategoriesRoute::class) -> R.string.category_title
    destination.hasRoute(HabitNewRoute::class) -> R.string.habit_new_title
    destination.hasRoute(HabitDetailRoute::class) -> R.string.habit_detail_title
    destination.hasRoute(HabitEditRoute::class) -> R.string.habit_edit_title
    destination.hasRoute(EventNewRoute::class) -> R.string.event_new_title
    destination.hasRoute(EventEditRoute::class) -> R.string.event_edit_title
    destination.hasRoute(GoalsRoute::class) -> R.string.goals_title
    destination.hasRoute(StatsRoute::class) -> R.string.stats_title
    destination.hasRoute(CustomizeRoute::class) -> R.string.screen_customize
    // 日历与设置已从底栏搬到抽屉，按二级页呈现（返回箭头 + 隐藏底栏）。
    destination.hasRoute(CalendarRoute::class) -> R.string.screen_calendar
    destination.hasRoute(MoreRoute::class) -> R.string.drawer_settings
    destination.hasRoute(GoalNewRoute::class) -> R.string.goal_new_title
    destination.hasRoute(GoalDetailRoute::class) -> R.string.goal_detail_title
    destination.hasRoute(GoalEditRoute::class) -> R.string.goal_edit_title
    destination.hasRoute(QuadrantsRoute::class) -> R.string.tools_quadrants
    destination.hasRoute(AnniversariesRoute::class) -> R.string.tools_anniversaries
    destination.hasRoute(IntervalRoute::class) -> R.string.screen_interval
    else -> R.string.app_name
}

private fun NavHostController.navigateToTab(tab: TabDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
