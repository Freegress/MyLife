package com.mylife.efficiency.ui.screens.home

import androidx.annotation.StringRes
import com.mylife.efficiency.R

/**
 * 首页可配置模块。
 *
 * 阶段 7 的"首页模块显示/隐藏与排序"落在这里：设置里存的是键列表
 * （`AppSettings.homeModules`），首页按这个顺序逐个渲染；没列进去的就不渲染。
 *
 * 四条规则：
 * - 空列表 = 默认全开（与阶段 3~6 的固定顺序一致，升级后首页不会突然变空）；
 * - [NONE] 是"用户把全部模块都关了"的哨兵。没有它就无法区分
 *   "从没设置过"（空列表 = 全开）与"全部关掉"（也该是空列表）——
 *   少了这个哨兵，关掉最后一个模块会立刻把它自己变回来；
 * - 未知键忽略，重复键只留第一次；
 * - 键是字符串而不是枚举下标，以后加模块不会破坏已存的偏好。
 */
internal object HomeModules {

    const val OVERVIEW = "overview"
    const val TIMELINE = "timeline"
    const val HABITS = "habits"
    const val OTHER = "other"

    /** 哨兵：全部关闭。 */
    const val NONE = "none"

    /** 默认顺序：概览 → 今日安排 → 今日习惯 → 其他任务。 */
    val all: List<String> = listOf(OVERVIEW, TIMELINE, HABITS, OTHER)

    /** 解析成实际渲染顺序。保留用户排定的相对顺序，不补默认顺序。 */
    fun orderOf(stored: List<String>): List<String> {
        if (stored.isEmpty()) return all
        if (NONE in stored) return emptyList()
        val picked = buildList {
            stored.forEach { key ->
                if (key !in all) return@forEach
                if (contains(key)) return@forEach
                add(key)
            }
        }
        return picked
    }

    fun isVisible(stored: List<String>, key: String): Boolean = key in orderOf(stored)

    /** 勾选/取消某个模块。返回要写回设置的新列表。 */
    fun toggle(stored: List<String>, key: String, enabled: Boolean): List<String> {
        val current = orderOf(stored).toMutableList()
        if (enabled) {
            if (key !in current) current.add(key)
        } else {
            current.remove(key)
        }
        return if (current.isEmpty()) listOf(NONE) else current
    }

    /** 上移/下移一个模块。delta = -1 上移，+1 下移。 */
    fun move(stored: List<String>, key: String, delta: Int): List<String> {
        val current = orderOf(stored).toMutableList()
        val from = current.indexOf(key)
        if (from < 0) return current.ifEmpty { listOf(NONE) }
        val to = (from + delta).coerceIn(0, current.lastIndex)
        if (from == to) return current
        current.removeAt(from)
        current.add(to, key)
        return current
    }

    @StringRes
    fun labelResOf(key: String): Int = when (key) {
        OVERVIEW -> R.string.home_module_overview
        TIMELINE -> R.string.home_module_timeline
        HABITS -> R.string.home_module_habits
        OTHER -> R.string.home_module_other
        else -> R.string.app_name
    }
}