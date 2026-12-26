package com.mylife.efficiency.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 底部导航的结构约束。
 *
 * 阶段 8 按参考 App（HabitNow）重排：底部栏 5 项 首页/习惯/任务/工具/专注；
 * 日历并进首页、设置与分类等移到侧边栏抽屉，因此 Calendar 与 More 退出一级入口，
 * 但路由保留（任务编辑页"在日历中查看"仍会用它）。
 * 这些约束一旦破了，用户可能把某个功能彻底藏没，所以用测试守住。
 */
class TabDestinationTest {

    @Test
    fun `seven destinations three of which live outside the bottom bar`() {
        assertEquals(7, TabDestination.entries.size)
        assertEquals(
            listOf(
                TabDestination.Home,
                TabDestination.Habits,
                TabDestination.Tasks,
                TabDestination.Tools,
                TabDestination.Focus,
            ),
            TabDestination.bottomBarTabs,
        )
        assertFalse(TabDestination.Calendar.inBottomBar)
        assertFalse(TabDestination.More.inBottomBar)
    }

    @Test
    fun `default order matches the reference app`() {
        assertEquals(
            listOf(
                TabDestination.Home,
                TabDestination.Habits,
                TabDestination.Tasks,
                TabDestination.Tools,
                TabDestination.Focus,
                TabDestination.Calendar,
                TabDestination.More,
            ),
            TabDestination.entries.toList(),
        )
    }

    @Test
    fun `every tab has a distinct route label and key`() {
        val routes = TabDestination.entries.map { it.route::class }
        assertEquals(routes.size, routes.toSet().size)

        val labels = TabDestination.entries.map { it.labelRes }
        assertEquals(labels.size, labels.toSet().size)

        val keys = TabDestination.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)

        TabDestination.entries.forEach { tab ->
            assertTrue("labelRes must be set for " + tab.name, tab.labelRes != 0)
            assertTrue("titleRes must be set for " + tab.name, tab.titleRes != 0)
            assertTrue("key must be set for " + tab.name, tab.key.isNotBlank())
        }
    }

    @Test
    fun `empty stored order means every bottom bar tab visible`() {
        assertEquals(TabDestination.bottomBarTabs, TabDestination.visibleTabs(emptyList()))
    }

    @Test
    fun `stored order wins and home stays first`() {
        val visible = TabDestination.visibleTabs(listOf("focus", "home"))
        assertEquals(listOf(TabDestination.Home, TabDestination.Focus), visible)
    }

    @Test
    fun `unknown and duplicated keys are ignored`() {
        val visible = TabDestination.visibleTabs(listOf("focus", "focus", "nope", "tasks"))
        assertEquals(
            listOf(TabDestination.Home, TabDestination.Focus, TabDestination.Tasks),
            visible,
        )
    }

    @Test
    fun `tabs outside the bottom bar are not selectable`() {
        val visible = TabDestination.visibleTabs(listOf("calendar", "more"))
        assertEquals(TabDestination.bottomBarTabs, visible)
    }

    @Test
    fun `home cannot be hidden`() {
        val stored = TabDestination.withVisibility(emptyList(), TabDestination.Home, false)
        assertTrue(TabDestination.visibleTabs(stored).contains(TabDestination.Home))
    }

    @Test
    fun `hiding a tab writes an explicit list instead of an empty one`() {
        val stored = TabDestination.withVisibility(emptyList(), TabDestination.Habits, false)
        assertTrue(stored.isNotEmpty())
        assertFalse(TabDestination.visibleTabs(stored).contains(TabDestination.Habits))
    }

    @Test
    fun `hidden tabs are reported so the more page can offer a way back`() {
        val stored = listOf("home", "tasks", "tools")
        val hidden = TabDestination.hiddenTabs(stored)
        assertEquals(listOf(TabDestination.Habits, TabDestination.Focus), hidden)
    }

    @Test
    fun `moving a tab swaps it with its neighbour`() {
        val stored = TabDestination.moved(emptyList(), TabDestination.Tools, -1)
        val visible = TabDestination.visibleTabs(stored)
        assertEquals(
            listOf(
                TabDestination.Home,
                TabDestination.Habits,
                TabDestination.Tools,
                TabDestination.Tasks,
                TabDestination.Focus,
            ),
            visible,
        )
    }

    @Test
    fun `moving past the edge keeps the order stable`() {
        val stored = TabDestination.moved(emptyList(), TabDestination.Home, -1)
        assertEquals(TabDestination.bottomBarTabs, TabDestination.visibleTabs(stored))
    }
}