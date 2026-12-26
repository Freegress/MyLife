package com.mylife.efficiency.ui.screens.tools

/**
 * 工具卡顺序的解析与调整。
 *
 * 为什么单独成文件：顺序规则同时被「持久化层（AppSettings.toolsOrder）」和「工具页拖拽」需要，
 * 而放在 Composable 里就只能在设备上验；这里的三个函数都是纯函数，可以在 JVM 单测里把
 * 空存储、脏数据、版本升级这几条边界一次覆盖掉。
 *
 * 存储形态是 [String]（[ToolEntry.name]）而不是序号：序号在增删工具后会全部错位，
 * 名字则允许「老版本存的顺序 + 新增工具自动补位」这种向后兼容的解析。
 */
object ToolOrder {

    /**
     * 默认顺序：把最常用的放前面。
     *
     * 必须覆盖 [ToolEntry.entries] 的全部值（有单测守着）——漏一个就意味着那个工具
     * 在空存储时永远排不上号。
     */
    val defaultOrder: List<ToolEntry> = listOf(
        ToolEntry.Calendar,
        ToolEntry.Interval,
        ToolEntry.Quadrants,
        ToolEntry.Anniversaries,
        ToolEntry.Notes,
        ToolEntry.Calculator,
    )

    /**
     * 把持久化的名字列表解析成真实顺序。
     *
     * 三条规则：
     * 1. 空列表 = 用户没拖过，用 [defaultOrder]；
     * 2. 认不出的名字直接丢掉（工具被删掉后遗留的脏数据，不能变成空卡片）；
     * 3. 名字列表里没有的工具按 [defaultOrder] 的次序追加到末尾——这样版本升级新增工具时
     *    老用户不会看不到它。
     */
    fun resolveOrder(stored: List<String>): List<ToolEntry> {
        if (stored.isEmpty()) return defaultOrder

        val byName = ToolEntry.entries.associateBy { it.name }
        val placed = LinkedHashSet<ToolEntry>(stored.size)
        for (key in stored) {
            val entry = byName[key] ?: continue
            placed += entry // 重复键在 Set 里自然合并，避免同一张卡片出现两次
        }
        return buildList(placed.size + defaultOrder.size) {
            addAll(placed)
            defaultOrder.filterNot { it in placed }.forEach { add(it) }
        }
    }

    /**
     * 拖拽换位：把 [from] 处的工具移到 [to] 处，其余元素顺次让位（插入式，不是交换）。
     *
     * 越界/原地不动都原样返回同一个实例，调用方可以用 `===` 或相等性判断“没变化”，
     * 省掉一次无意义的持久化写入。
     */
    fun move(list: List<ToolEntry>, from: Int, to: Int): List<ToolEntry> {
        if (from == to) return list
        if (from !in list.indices || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** 需要写进 `AppSettings.toolsOrder` 的存储形态。 */
    fun keysOf(order: List<ToolEntry>): List<String> = order.map { it.name }
}
