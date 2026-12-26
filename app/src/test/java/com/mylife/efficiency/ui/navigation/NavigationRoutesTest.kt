package com.mylife.efficiency.ui.navigation

import kotlinx.serialization.serializer
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 路由序列化冒烟测试。
 *
 * 起因：`HabitNewRoute` 的 `@Serializable` 被误删后，代码**能编译**、单测**全绿**，
 * 但真机一启动就崩在 `NavDestinationBuilder` -> "Serializer for class ... is not found"，
 * 整个 App 进不去。这条测试把"注册序列化器"变成编译后就能发现的事。
 */
class NavigationRoutesTest {

    @Test
    fun `每个路由都有序列化器`() {
        val routes = listOf(
            HomeRoute,
            CalendarRoute,
            TasksRoute,
            HabitsRoute,
            MoreRoute,
            QuadrantsRoute,
            AnniversariesRoute,
            TaskNewRoute(),
            TaskNewRoute(priorityRank = 4, date = 20_000L),
            TaskEditRoute(taskId = 1L),
            CategoriesRoute,
            HabitNewRoute,
            HabitDetailRoute(habitId = 1L),
            HabitEditRoute(habitId = 1L),
            EventNewRoute(startMillis = 0L),
            EventEditRoute(eventId = 1L),
        )
        routes.forEach { route ->
            assertNotNull(
                "路由 ${route::class.simpleName} 缺少 @Serializable",
                serializer(route::class.java),
            )
        }
    }
}
