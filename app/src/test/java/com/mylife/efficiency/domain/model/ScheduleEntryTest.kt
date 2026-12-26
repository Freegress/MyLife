package com.mylife.efficiency.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ScheduleEntryTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = Instant.parse("2026-10-29T00:00:00Z")

    @Test
    fun `evening entry within one day does not cross days`() {
        val entry = ScheduleEntry(
            title = "复盘",
            startAt = Instant.parse("2026-10-29T11:00:00Z"), // 19:00 +08
            endAt = Instant.parse("2026-10-29T12:00:00Z"), // 20:00 +08
            createdAt = day,
        )
        assertFalse(entry.crossesDays(zone))
    }

    @Test
    fun `22 to 02 entry crosses days`() {
        val entry = ScheduleEntry(
            title = "夜间部署",
            startAt = Instant.parse("2026-10-29T14:00:00Z"), // 22:00 +08
            endAt = Instant.parse("2026-10-29T18:00:00Z"), // 次日 02:00 +08
            createdAt = day,
        )
        assertTrue(entry.crossesDays(zone))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `end before start is rejected`() {
        ScheduleEntry(
            title = "错误日程",
            startAt = Instant.parse("2026-10-29T12:00:00Z"),
            endAt = Instant.parse("2026-10-29T11:00:00Z"),
            createdAt = day,
        )
    }
}
