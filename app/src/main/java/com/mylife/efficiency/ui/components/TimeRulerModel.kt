package com.mylife.efficiency.ui.components

/** 钟点可以跨 0 循环。时长和间隔在边界停止，不能把最大值误滑成最小值。 */
internal fun IntRange.tickAt(index: Int, cyclic: Boolean): Int =
    if (cyclic) first + Math.floorMod(index - first, last - first + 1) else index.coerceIn(this)
