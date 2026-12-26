package com.mylife.efficiency.data.local

import com.mylife.efficiency.domain.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** 转换器的往返一致性：数据库里存的是数字，读回来必须还是原来的值。 */
class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `instant round trips through epoch millis`() {
        val instant = Instant.ofEpochMilli(1_793_260_800_123L)
        val stored = converters.instantToEpochMilli(instant)

        assertEquals(1_793_260_800_123L, stored)
        assertEquals(instant, converters.epochMilliToInstant(stored))
        assertNull(converters.instantToEpochMilli(null))
        assertNull(converters.epochMilliToInstant(null))
    }

    @Test
    fun `local date round trips through epoch day without timezone drift`() {
        val date = LocalDate.of(2026, 10, 29)
        val stored = converters.localDateToEpochDay(date)

        assertEquals(date.toEpochDay(), stored)
        assertEquals(date, converters.epochDayToLocalDate(stored))
        assertNull(converters.localDateToEpochDay(null))
    }

    @Test
    fun `priority survives the rank round trip`() {
        Priority.entries.forEach { priority ->
            assertEquals(priority, converters.rankToPriority(converters.priorityToRank(priority)))
        }
        // 未知 rank 回落 MEDIUM，不让脏数据崩掉列表
        assertEquals(Priority.MEDIUM, converters.rankToPriority(99))
    }
}
