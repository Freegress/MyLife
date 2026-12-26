package com.mylife.efficiency.ui.screens.tools

import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.screens.focus.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlannerTest {
    private val today = LocalDate.of(2028, 2, 29)
    private val now = Instant.parse("2028-02-29T00:00:00Z")

    @Test fun countdownUsesLocalDaysAndFavorsUpcomingDates() {
        fun anniversary(day: LocalDate) = Anniversary("纪念日", day.toEpochDay())
        val yesterday = anniversary(today.minusDays(1))
        val tomorrow = anniversary(today.plusDays(1))
        val same = anniversary(today)
        val later = anniversary(today.plusDays(365))
        assertEquals(2L, tomorrow.daysFrom(today.minusDays(1)))
        assertEquals(0L, same.daysFrom(today))
        assertEquals(-1L, yesterday.daysFrom(today))
        val sorted = listOf(yesterday, tomorrow, later, same).byProximity(today)
        assertEquals(listOf(same, tomorrow, later, yesterday), sorted)
        assertEquals(0L, AnniversaryList(today, sorted).remaining)
        assertNull(AnniversaryList(today, listOf(yesterday)).remaining)
    }

    @Test fun eachOpenTaskAppearsInOneQuadrantAndCanMove() {
        val tasks = Priority.entries.map {
            Task(id = it.rank.toLong(), title = it.name, priority = it, createdAt = now, updatedAt = now)
        }
        val grouped = pendingByPriority(tasks + tasks.first().copy(id = 5L, status = TaskStatus.DONE))
        assertEquals(4, grouped.size)
        tasks.forEach { assertEquals(listOf(it), grouped[it.priority]) }
        val moved = tasks.first().copy(priority = Priority.URGENT)
        assertEquals(mapOf(Priority.URGENT to listOf(moved)), pendingByPriority(listOf(moved)))
    }

    @Test fun countUpNeverInheritsTheCountdownTargetOnRestore() {
        val active = FocusSession(startedAt = now, segmentStartedAt = now)
        assertNull(focusTarget(null, true, 25))
        assertNull(focusTarget(active, false, 25))
        assertEquals(1500, focusTarget(null, false, 25))
        assertEquals(60, focusTarget(active.copy(plannedSeconds = 60), true, 25))
        assertEquals(FocusPhase.RUNNING, focusPhaseOf(active, 7201))
        assertEquals("2:00:01", formatClock(7201))
        assertEquals(FocusPhase.REACHED, focusPhaseOf(active.copy(plannedSeconds = 60), 60))
    }
}
