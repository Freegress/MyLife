package com.mylife.efficiency.ui.screens.intervals

import com.mylife.efficiency.domain.reminder.IntervalRules

/**
 * 间隔的人话形态。
 *
 * 界面上不能直接显示"45"或"120"这种裸数字：用户看不出是分钟还是小时。
 * 这里把分钟数归一到三种说法，文案由界面用 stringResource 拼，
 * 所以本文件是纯 Kotlin（可单测、不依赖 Android 资源）。
 */
sealed interface IntervalLabel {
    data class Minutes(val value: Int) : IntervalLabel

    data class Hours(val value: Int) : IntervalLabel

    /** 24 小时：说"每天一次"比"每 24 小时"更像人话。 */
    data object Day : IntervalLabel
}

/**
 * 定时提醒的展示与输入换算（纯函数）。
 *
 * 单测只钉这几件事：整点小时要说成小时、24 小时说成"每天"、
 * 输入解析拒绝小数/负数/字母、越界交给调用方报错而不是悄悄夹断。
 */
object IntervalDisplay {

    /** 列表里"每 45 分钟 / 每 2 小时 / 每天一次"的形态。 */
    fun labelOf(minutes: Int): IntervalLabel {
        val safe = IntervalRules.coerceIntervalMinutes(minutes)
        return when {
            safe >= IntervalRules.MAX_INTERVAL_MINUTES -> IntervalLabel.Day
            safe % 60 == 0 -> IntervalLabel.Hours(safe / 60)
            else -> IntervalLabel.Minutes(safe)
        }
    }

    /**
     * 输入框里"数字 + 单位"换算成分钟。
     *
     * 返回 null 表示数字不合法（0、负数、溢出）：调用方据此显示错误，
     * 不做 [IntervalRules.coerceIntervalMinutes] 那种静默夹断——用户输入 48 小时
     * 必须看到"太长了"的提示，而不是转身变成 24 小时。
     */
    fun totalMinutes(amount: Int, inHours: Boolean): Int? {
        if (amount <= 0) return null
        val minutes = if (inHours) amount.toLong() * 60L else amount.toLong()
        if (minutes > Int.MAX_VALUE) return null
        return minutes.toInt()
    }

    /** 只接受纯数字串（不认小数、不认符号、不认空格分隔）。 */
    fun parseAmount(raw: String): Int? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (!text.all { it.isDigit() }) return null
        return text.toIntOrNull()
    }

    /** 是否落在产品范围（1 分钟 ~ 24 小时）内。 */
    fun isWithinRange(minutes: Int): Boolean =
        minutes in IntervalRules.MIN_INTERVAL_MINUTES..IntervalRules.MAX_INTERVAL_MINUTES

    /**
     * 切换单位时尽量保住用户已经填的数字。
     *
     * 分钟→小时只在能整除时保留（120 分钟 → 2 小时；45 分钟 → 清空让用户重填，
     * 因为显示"1"会被误解成 1 小时）；小时→分钟总是能换算。
     */
    fun convertAmount(raw: String, fromHours: Boolean, toHours: Boolean): String {
        if (fromHours == toHours) return raw
        val amount = parseAmount(raw) ?: return ""
        val minutes = totalMinutes(amount, fromHours) ?: return ""
        return if (toHours) {
            if (minutes % 60 == 0) (minutes / 60).toString() else ""
        } else {
            minutes.toString()
        }
    }
}