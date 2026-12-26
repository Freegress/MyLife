package com.mylife.efficiency.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 日期时间的展示格式集中在这里。
 *
 * 规则：所有"今天/明天/昨天"的判断都必须传入同一个 [today]，不要各自调用 LocalDate.now()，
 * 否则跨零点时同一个页面会出现两种"今天"。
 */
object DateTimeFormat {

    private val monthDay = DateTimeFormatter.ofPattern("M 月 d 日", Locale.CHINA)
    private val monthDayWeek = DateTimeFormatter.ofPattern("M 月 d 日 EEE", Locale.CHINA)
    private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

    const val NO_DATE: String = "未设置"

    fun timeOf(instant: Instant?, zone: ZoneId): String =
        instant?.let { clock.format(it.atZone(zone).toLocalTime()) } ?: NO_DATE

    /** 直接格式化一个 LocalTime（表单里还没合成 Instant 时用）。 */
    fun timeLabel(time: LocalTime?): String =
        time?.let { clock.format(it) } ?: NO_DATE

    /** 相对日期：今天 / 明天 / 昨天 / 10 月 31 日 周五。 */
    fun relativeDate(date: LocalDate?, today: LocalDate): String {
        if (date == null) return NO_DATE
        return when (date) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            today.minusDays(1) -> "昨天"
            else -> monthDayWeek.format(date)
        }
    }

    /** 截止时间展示：今天 18:00 / 明天 / 10 月 31 日 周五。 */
    fun dueLabel(dueAt: Instant?, today: LocalDate, zone: ZoneId): String {
        if (dueAt == null) return NO_DATE
        val date = dueAt.atZone(zone).toLocalDate()
        val dateText = relativeDate(date, today)
        val time = dueAt.atZone(zone).toLocalTime()
        return if (time == LocalTime.MIDNIGHT) dateText else dateText + " " + clock.format(time)
    }

    fun monthDayOf(date: LocalDate): String = monthDay.format(date)

    fun weekName(date: LocalDate): String =
        DateTimeFormatter.ofPattern("EEEE", Locale.CHINA).format(date)

    /** 用于编辑表单：日期 + 时间。 */
    fun dateTimeLabel(date: LocalDate?, time: LocalTime?, today: LocalDate): String {
        if (date == null) return NO_DATE
        val dateText = relativeDate(date, today)
        return if (time == null) dateText else dateText + " " + clock.format(time)
    }

    /** 短星期：周一 / 周二（参考 App 日期条第一行的小字）。 */
    fun weekShort(date: LocalDate): String =
        DateTimeFormatter.ofPattern("E", Locale.CHINA).format(date)

    /** 日号：30（参考 App 日期条第二行的大字）。 */
    fun dayOfMonth(date: LocalDate): String = date.dayOfMonth.toString()

    /** 侧边栏头部：10 月 30 日 周五。 */
    fun monthDayWeekOf(date: LocalDate): String = monthDayWeek.format(date)
}
