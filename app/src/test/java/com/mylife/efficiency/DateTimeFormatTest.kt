package com.mylife.efficiency

import com.mylife.efficiency.ui.util.DateTimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 日期/时间展示的纯逻辑测试。
 * 这些文案是用户每天都要看的，改格式必须有测试兜底。
 */
class DateTimeFormatTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 3, 10)

    @Test
    fun relativeDate_coversNeighbours() {
        assertEquals("今天", DateTimeFormat.relativeDate(today, today))
        assertEquals("明天", DateTimeFormat.relativeDate(today.plusDays(1), today))
        assertEquals("昨天", DateTimeFormat.relativeDate(today.minusDays(1), today))
    }

    @Test
    fun relativeDate_fallsBackToMonthDayAndWeekday() {
        assertEquals("3 月 20 日 周五", DateTimeFormat.relativeDate(LocalDate.of(2026, 3, 20), today))
    }

    @Test
    fun relativeDate_handlesMissingDate() {
        assertEquals(DateTimeFormat.NO_DATE, DateTimeFormat.relativeDate(null, today))
    }

    @Test
    fun dueLabel_omitsMidnightTime() {
        val midnight = LocalDate.of(2026, 3, 12).atStartOfDay(zone).toInstant()
        assertEquals("3 月 12 日 周四", DateTimeFormat.dueLabel(midnight, today, zone))
    }

    @Test
    fun dueLabel_keepsTimeWhenNotMidnight() {
        val at1800 = LocalDate.of(2026, 3, 12).atTime(18, 0).atZone(zone).toInstant()
        assertEquals("3 月 12 日 周四 18:00", DateTimeFormat.dueLabel(at1800, today, zone))
    }

    @Test
    fun dueLabel_handlesNull() {
        assertEquals(DateTimeFormat.NO_DATE, DateTimeFormat.dueLabel(null, today, zone))
    }

    @Test
    fun timeLabels_use24HourClock() {
        assertEquals("09:05", DateTimeFormat.timeLabel(LocalTime.of(9, 5)))
        assertEquals(DateTimeFormat.NO_DATE, DateTimeFormat.timeLabel(null))
        val instant = LocalDate.of(2026, 3, 10).atTime(7, 30).atZone(zone).toInstant()
        assertEquals("07:30", DateTimeFormat.timeOf(instant, zone))
        assertEquals(DateTimeFormat.NO_DATE, DateTimeFormat.timeOf(null, zone))
    }

    @Test
    fun monthDayAndWeekName() {
        assertEquals("3 月 10 日", DateTimeFormat.monthDayOf(today))
        assertEquals("星期二", DateTimeFormat.weekName(today))
        assertEquals("星期二", DateTimeFormat.weekName(LocalDate.of(2026, 3, 10)))
    }

    @Test
    fun dateTimeLabel_combinesDateAndTime() {
        assertEquals("今天 21:30", DateTimeFormat.dateTimeLabel(today, LocalTime.of(21, 30), today))
        assertEquals("明天", DateTimeFormat.dateTimeLabel(today.plusDays(1), null, today))
        assertEquals(DateTimeFormat.NO_DATE, DateTimeFormat.dateTimeLabel(null, LocalTime.NOON, today))
    }
}