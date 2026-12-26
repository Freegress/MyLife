package com.mylife.efficiency.ui.screens.calendar

import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "带我去日历那一天的这一刻" 的传递通道。
 *
 * 为什么不用路由参数：日历是一级 tab，走的是 popUpTo + saveState 的 tab 切换，
 * 往里塞日期参数会和"切 tab 保留各自状态"打架。改用一个应用级的一次性请求：
 * 任务编辑器写入，日历页读走后立刻清空——它只表达"这一次跳过去要看哪天"。
 */
class CalendarFocus {

    private val _pending = MutableStateFlow<Instant?>(null)
    val pending: StateFlow<Instant?> = _pending.asStateFlow()

    fun request(instant: Instant) {
        _pending.value = instant
    }

    /** 读走并清空，避免下次进日历又跳回老地方。 */
    fun consume(): Instant? {
        val value = _pending.value
        if (value != null) _pending.value = null
        return value
    }
}