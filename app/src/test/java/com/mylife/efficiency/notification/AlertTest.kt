package com.mylife.efficiency.notification

import com.mylife.efficiency.domain.model.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AlertTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2026, 12, 26)
    private val now = day.atTime(8, 30).atZone(zone).toInstant()
    private val data = AgendaData(AppSettings(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), zone)
    private val habit = Habit(7, name = "水", targetValue = 2.0, recordType = HabitRecordType.COUNT,
        createdAt = now, reminderMinutesOfDay = 540)

    @Test fun advanceReminderPointsToActualTaskDayAndSkipsDoneOccurrence() {
        val first = day.minusDays(800)
        val start = first.atTime(0, 10).atZone(zone).toInstant()
        val task = Task(23, "夜间", createdAt = start, updatedAt = start, plannedStartAt = start,
            reminderAt = start.minusSeconds(1800), repeat = Repeat.daily(),
            occurrences = mapOf(day.plusDays(1) to TaskOccurrence(completedAt = now)))
        val agenda = data.copy(tasks = listOf(task))
        val entry = agenda.upcoming(now).single()
        assertEquals(day.plusDays(2), entry.ref.day)
        assertEquals(day.plusDays(1).atTime(23, 40).atZone(zone).toInstant(), entry.at)
        assertEquals(entry.ref.day, agenda.task(entry.ref)?.occurrenceDate)
        assertFalse(agenda.valid(entry.ref.copy(day = day.plusDays(1))))
        assertEquals(entry.ref, AlertRef.parse(entry.ref.token))
        assertNull(AlertRef.parse("TASK/bad"))
    }

    @Test fun weeklyEventUsesItsStartDayEvenWhenReminderIsOnSunday() {
        val monday = LocalDate.of(2026, 12, 21)
        val start = monday.atTime(0, 5).atZone(zone).toInstant()
        val entry = ScheduleEntry(title = "例会", startAt = start, endAt = start.plusSeconds(3600),
            createdAt = start, reminderAt = start.minusSeconds(900), repeat = Repeat.weekly(monday.dayOfWeek))
        val next = data.copy(events = listOf(entry)).upcoming(now).single()
        assertEquals(monday.plusWeeks(1), next.ref.day)
        assertEquals(monday.plusDays(6).atTime(23, 50).atZone(zone).toInstant(), next.at)
    }

    @Test fun countPreservesNotesRollsToNextDayAndStopsAcceptingTaps() {
        val one = requireNotNull(habit.quickRecord(day, null, now, false)).copy(note = "备注", id = 4)
        val two = requireNotNull(habit.quickRecord(day, one, now.plusSeconds(5), false))
        assertEquals(HabitStatus.MISSED, one.status)
        assertEquals(HabitStatus.DONE, two.status)
        assertEquals(4L, two.id)
        assertEquals("备注", two.note)
        assertNull(habit.quickRecord(day, two, now, false))
        val agenda = data.copy(habits = listOf(habit))
        val ref = agenda.upcoming(now).single().ref
        assertTrue(agenda.copy(records = listOf(one)).valid(ref))
        for (record in listOf(two, requireNotNull(habit.quickRecord(day, one, now, true)))) {
            val updated = agenda.copy(records = listOf(record))
            assertFalse(updated.valid(ref))
            assertEquals(day.plusDays(1), updated.upcoming(now).single().ref.day)
        }
    }

    @Test fun onlySimpleHabitsSupportOneTapAndCannotBeCompletedTwice() {
        assertNull(habit.copy(recordType = HabitRecordType.DURATION).quickRecord(day, null, now, false))
        assertNull(habit.copy(archived = true).quickRecord(day, null, now, false))
        val check = habit.copy(recordType = HabitRecordType.CHECK, targetValue = 1.0)
        val done = check.quickRecord(day, null, now, false)
        assertEquals(HabitStatus.DONE, done?.status)
        assertNull(check.quickRecord(day, done, now, true))
    }

    @Test fun legacyAnniversariesStaySilentAndLeadCanCrossYearBoundary() {
        val legacy = Json.decodeFromString<Anniversary>("""{"title":"元旦","epochDay":${day.plusDays(6).toEpochDay()}}""")
        assertTrue(data.copy(dates = listOf(legacy)).upcoming(now).isEmpty())
        val date = legacy.copy(reminderDaysBefore = 3, reminderMinutes = 600)
        val agenda = data.copy(dates = listOf(date))
        val reminder = agenda.upcoming(now).single()
        assertEquals(day.plusDays(3).atTime(10, 0).atZone(zone).toInstant(), reminder.at)
        assertEquals(date.date, reminder.ref.day)
        assertEquals(date.title, agenda.title(reminder.ref))
        assertTrue(agenda.upcoming(reminder.at).isEmpty())
        assertFalse(data.valid(reminder.ref))
    }

    @Test fun concurrentAlarmsAreKeptAndMasterSwitchCoversAllKinds() {
        val at = now.plusSeconds(1800)
        val agenda = data.copy(habits = listOf(habit),
            tasks = listOf(Task(7, "任务", createdAt = now, updatedAt = now, reminderAt = at)),
            dates = listOf(Anniversary("纪念日", day.toEpochDay(), reminderDaysBefore = 0)),
            intervals = listOf(IntervalReminder(7, "间隔", intervalMinutes = 30, anchorAt = now)))
        val batch = agenda.upcoming(now)
        assertEquals(4, batch.map { it.ref.token }.distinct().size)
        assertTrue(batch.all { it.at == at && agenda.valid(it.ref) })
        val off = agenda.copy(settings = AppSettings(remindersEnabled = false))
        assertTrue(off.upcoming(now).isEmpty())
        assertTrue(batch.none { off.valid(it.ref) })
    }
}
