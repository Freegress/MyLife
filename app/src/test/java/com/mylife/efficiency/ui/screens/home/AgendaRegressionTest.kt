package com.mylife.efficiency.ui.screens.home

import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.screens.calendar.occurrenceOn
import com.mylife.efficiency.ui.screens.calendar.taskBlock
import com.mylife.efficiency.ui.screens.focus.deadline
import com.mylife.efficiency.ui.screens.tasks.TaskFilter
import com.mylife.efficiency.ui.screens.tasks.filteredInstances
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AgendaRegressionTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 26)
    private val start = today.atTime(9, 0).atZone(zone).toInstant()
    private val task = Task(1, "复习", createdAt = start, updatedAt = start, plannedStartAt = start)

    @Test fun allSpansMonthsWhileTodayKeepsCompletedTasks() {
        val past = task.copy(id = 2, plannedStartAt = start.minusSeconds(86400 * 60L))
        val done = task.copy(status = TaskStatus.DONE, completedAt = start)
        val future = task.copy(id = 3, plannedStartAt = start.plusSeconds(86400 * 60L))
        val all = allAgendaEntries(listOf(past, done, future), emptyList(), emptyList(), emptyList(), today, zone)
        assertEquals(3, all.size)
        assertTrue(all.getValue(today).single().done)
        assertEquals(listOf(done), filteredInstances(done, TaskFilter.TODAY, today, zone))
        assertTrue(filteredInstances(past.copy(dueAt = start), TaskFilter.TODAY, today, zone).isEmpty())
    }

    @Test fun weekAndCalendarProjectTheSameOccurrence() {
        val tomorrow = today.plusDays(1)
        val later = start.plusSeconds(86400 + 900)
        val daily = task.copy(repeat = Repeat.daily(), occurrences = mapOf(
            today to TaskOccurrence(completedAt = start), tomorrow to TaskOccurrence(startAt = later),
        ))
        assertNull(daily.onDate(today.minusDays(1), zone))
        val week = filteredInstances(daily, TaskFilter.WEEK, today, zone)
        assertEquals(2, week.size)
        assertTrue(week.first().isCompleted)
        assertFalse(week.last().isCompleted)
        assertEquals(later, week.last().plannedStartAt)
        val block = taskBlock(daily)!!
        assertTrue(block.occurrenceOn(today, zone)!!.completed)
        val next = block.occurrenceOn(tomorrow, zone)!!
        assertEquals(later, next.startAt)
        assertEquals(later.plusSeconds(1800), next.endAt)
        assertFalse(next.completed)
        assertEquals(1, filteredInstances(daily, TaskFilter.WEEK, today, zone, DayOfWeek.SUNDAY).size)
    }

    @Test fun draggingKeepsDurationAndReminderAndClampsToDay() {
        val original = task.copy(plannedEndAt = start.plusSeconds(3600), reminderAt = start.minusSeconds(300))
        val shifted = original.movedTo(original.dragStartAt(2, zone))
        assertEquals(start.plusSeconds(1800), shifted.plannedStartAt)
        assertEquals(start.plusSeconds(5400), shifted.plannedEndAt)
        assertEquals(start.plusSeconds(1500), shifted.reminderAt)
        assertEquals(today.atStartOfDay(zone).toInstant(), original.dragStartAt(-100, zone))
        assertEquals(today.atTime(23, 59).atZone(zone).toInstant(), original.dragStartAt(100, zone))
    }

    @Test fun onlyRunningCountdownHasADeadlineAndPausesAreExcluded() {
        val session = FocusSession(startedAt = start, segmentStartedAt = start.plusSeconds(180),
            elapsedSeconds = 60, plannedSeconds = 300)
        assertEquals(start.plusSeconds(420), session.deadline())
        assertNull(session.copy(status = FocusStatus.PAUSED).deadline())
        assertNull(session.copy(plannedSeconds = null).deadline())
    }
}
