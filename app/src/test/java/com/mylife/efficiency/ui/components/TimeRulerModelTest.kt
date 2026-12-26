package com.mylife.efficiency.ui.components

import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.ui.screens.habits.editableAmount
import com.mylife.efficiency.ui.screens.habits.targetLabel
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeRulerModelTest {
    @Test fun durationStopsAtBothEnds() {
        val range = 5..180
        assertEquals(5, range.tickAt(-30, cyclic = false))
        assertEquals(25, range.tickAt(25, cyclic = false))
        assertEquals(180, range.tickAt(188, cyclic = false))
    }

    @Test fun clockRollsAcrossZero() {
        assertEquals(23, (0..23).tickAt(-1, cyclic = true))
        assertEquals(0, (0..23).tickAt(24, cyclic = true))
        assertEquals(59, (0..59).tickAt(-61, cyclic = true))
        assertEquals(5, (0..59).tickAt(125, cyclic = true))
    }

    @Test fun customHourUnitKeepsFractionalDuration() {
        val habit = Habit(
            name = "阅读", recordType = HabitRecordType.DURATION,
            unit = "小时", targetValue = 0.25, createdAt = Instant.EPOCH,
        )
        assertEquals("0.25 小时", habit.targetLabel())
        assertEquals("0.125", habit.editableAmount(0.125))
        assertEquals("10", habit.editableAmount(10.0))
    }
}
