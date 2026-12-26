package com.mylife.efficiency.ui.screens.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 工具顺序解析的单测。
 *
 * 这几条边界对应真实场景：
 * - 空存储 = 新用户 / 从没拖过；
 * - 显式顺序 = 用户拖过；
 * - 未知键 = 删掉的工具（任务/习惯/专注…）留在老数据里的名字；
 * - 缺项追加 = 版本升级新增了「定时提醒」这类工具，老用户不能看不到它。
 */
class ToolOrderTest {

    @Test
    fun `空存储返回默认顺序`() {
        assertEquals(ToolOrder.defaultOrder, ToolOrder.resolveOrder(emptyList()))
        assertEquals(ToolOrder.defaultOrder, ToolOrder.resolveOrder(listOf("", "  ")))
    }

    @Test
    fun `显式顺序生效`() {
        val stored = listOf("Calculator", "Calendar", "Notes", "Interval")

        assertEquals(
            listOf(
                ToolEntry.Calculator,
                ToolEntry.Calendar,
                ToolEntry.Notes,
                ToolEntry.Interval,
                ToolEntry.Quadrants,
                ToolEntry.Anniversaries,
            ),
            ToolOrder.resolveOrder(stored),
        )
    }

    @Test
    fun `未知键被丢弃`() {
        // Tasks / Habits / Focus 已经从 ToolEntry 里删掉了，老数据里还留着它们的名字。
        val stored = listOf("Tasks", "Interval", "Habits", "Calendar")

        assertEquals(
            listOf(ToolEntry.Interval, ToolEntry.Calendar, ToolEntry.Quadrants, ToolEntry.Anniversaries, ToolEntry.Notes, ToolEntry.Calculator),
            ToolOrder.resolveOrder(stored),
        )
    }

    @Test
    fun `新增工具追加末尾`() {
        // 老版本只存了三个工具的顺序，升级后新增的工具必须补在最后。
        val stored = listOf("Notes", "Calculator", "Calendar")

        assertEquals(
            listOf(ToolEntry.Notes, ToolEntry.Calculator, ToolEntry.Calendar, ToolEntry.Interval, ToolEntry.Quadrants, ToolEntry.Anniversaries),
            ToolOrder.resolveOrder(stored),
        )
    }

    @Test
    fun `重复键只保留第一次出现`() {
        val stored = listOf("Notes", "Notes", "Calculator")

        assertEquals(
            listOf(ToolEntry.Notes, ToolEntry.Calculator, ToolEntry.Calendar, ToolEntry.Interval, ToolEntry.Quadrants, ToolEntry.Anniversaries),
            ToolOrder.resolveOrder(stored),
        )
    }

    @Test
    fun `默认顺序覆盖全部枚举值`() {
        // 漏掉一个 enum 值意味着那个工具在空存储时永远排不上号。
        assertEquals(ToolEntry.entries.toSet(), ToolOrder.defaultOrder.toSet())
        assertEquals(ToolEntry.entries.size, ToolOrder.defaultOrder.size)
    }

    @Test
    fun `move 把元素插到目标位置`() {
        val order = listOf(ToolEntry.Calendar, ToolEntry.Interval, ToolEntry.Notes, ToolEntry.Calculator)

        assertEquals(
            listOf(ToolEntry.Interval, ToolEntry.Calendar, ToolEntry.Notes, ToolEntry.Calculator),
            ToolOrder.move(order, 1, 0),
        )
        assertEquals(
            listOf(ToolEntry.Calendar, ToolEntry.Notes, ToolEntry.Calculator, ToolEntry.Interval),
            ToolOrder.move(order, 1, 3),
        )
    }

    @Test
    fun `move 越界或原地不动时内容不变`() {
        val order = ToolOrder.defaultOrder

        // 调用方只关心「顺序没变」；内容相等就够了，不必把实现里的"返回同一实例"优化钉死。
        assertEquals(order, ToolOrder.move(order, 2, 2))
        assertEquals(order, ToolOrder.move(order, -1, 0))
        assertEquals(order, ToolOrder.move(order, 0, -1))
        assertEquals(order, ToolOrder.move(order, order.size, 0))
        assertEquals(order, ToolOrder.move(order, 0, order.size))
        assertEquals(emptyList<ToolEntry>(), ToolOrder.move(emptyList(), 0, 1))
    }

    @Test
    fun `keysOf 写回后能还原同样的顺序`() {
        val order = listOf(ToolEntry.Calculator, ToolEntry.Notes, ToolEntry.Interval, ToolEntry.Calendar,
            ToolEntry.Anniversaries, ToolEntry.Quadrants)
        val stored = ToolOrder.keysOf(order)

        assertEquals(listOf("Calculator", "Notes", "Interval", "Calendar", "Anniversaries", "Quadrants"), stored)
        assertEquals(order, ToolOrder.resolveOrder(stored))
    }

    @Test
    fun `defaultOrder 别名与 ToolOrder 一致`() {
        assertTrue(ToolEntry.defaultOrder == ToolOrder.defaultOrder)
    }
}
