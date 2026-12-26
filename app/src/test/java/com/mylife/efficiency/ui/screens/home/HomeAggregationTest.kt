package com.mylife.efficiency.ui.screens.home

import com.mylife.efficiency.ui.screens.tasks.TaskFilter
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首页聚合口径的单元测试。
 *
 * 首页把任务/习惯/日程三种数据揉进一个列表，最容易错的是"一条数据被算进两天"
 * 和"重复规则漏展开"这两件事，所以这里主要钉边界：
 * 任务归日的锚点、跨天日程、重复日程逐日展开、完成项沉底、筛选叠加、日期条打点。
 *
 * 固定时区 Asia/Shanghai、固定"今天"= 2026-03-10（周二），让断言可重复。
 */
class HomeAggregationTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val today: LocalDate = LocalDate.of(2026, 3, 10)

    private fun instant(date: LocalDate, hour: Int, minute: Int = 0): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()

    private fun task(
        id: Long,
        title: String = "任务$id",
        status: TaskStatus = TaskStatus.TODO,
        priority: Priority = Priority.MEDIUM,
        plannedStartAt: Instant? = null,
        dueAt: Instant? = null,
        reminderAt: Instant? = null,
        completedAt: Instant? = null,
        // 归日锚点是 plannedStartAt → dueAt → completedAt → createdAt，
        // 想造"今天但没有时刻"的任务，只能把创建时间放到今天。
        createdAt: Instant = instant(today.minusDays(30), 9),
    ) = Task(
        id = id,
        title = title,
        status = status,
        priority = priority,
        createdAt = createdAt,
        updatedAt = createdAt,
        dueAt = dueAt,
        plannedStartAt = plannedStartAt,
        completedAt = completedAt,
        reminderAt = reminderAt,
    )

    private fun habit(
        id: Long,
        name: String = "习惯$id",
        repeat: Repeat = Repeat.daily(),
        sortOrder: Int = 0,
        archived: Boolean = false,
        reminderMinutesOfDay: Int? = null,
    ) = Habit(
        id = id,
        name = name,
        repeat = repeat,
        sortOrder = sortOrder,
        archived = archived,
        reminderMinutesOfDay = reminderMinutesOfDay,
        createdAt = instant(today.minusDays(30), 9),
    )

    private fun record(habitId: Long, date: LocalDate, value: Double = 1.0) = HabitRecord(
        habitId = habitId,
        date = date,
        value = value,
        createdAt = instant(date, 8),
        updatedAt = instant(date, 8),
    )

    private fun event(
        id: Long,
        title: String = "日程$id",
        startAt: Instant,
        endAt: Instant,
        allDay: Boolean = false,
        repeat: Repeat = Repeat.none,
        reminderAt: Instant? = null,
    ) = ScheduleEntry(
        id = id,
        title = title,
        startAt = startAt,
        endAt = endAt,
        allDay = allDay,
        repeat = repeat,
        reminderAt = reminderAt,
        createdAt = instant(today.minusDays(30), 9),
    )

    private fun entriesOf(
        date: LocalDate,
        tasks: List<Task> = emptyList(),
        habits: List<Habit> = emptyList(),
        records: List<HabitRecord> = emptyList(),
        events: List<ScheduleEntry> = emptyList(),
    ) = homeDayEntries(
        date = date,
        tasks = tasks,
        habits = habits,
        habitRecords = records,
        events = events,
        today = today,
        zone = zone,
    )

    // ---------- 日期条 ----------

    @Test
    fun monthIncludesCompleteWeeksAndNeighborDays() {
        val dates = homeDateRange(LocalDate.of(2026, 3, 10))
        assertEquals(42, dates.size)
        assertEquals(LocalDate.of(2026, 2, 23), dates.first())
        assertEquals(LocalDate.of(2026, 4, 5), dates.last())
        assertEquals(29, homeDateRange(LocalDate.of(2024, 2, 1)).count { it.monthValue == 2 })
    }

    @Test
    fun todayAndWeekAlwaysUseCurrentDate() {
        val other = today.minusMonths(2)
        fun dates(filter: TaskFilter) = agendaDates(other, today, DayOfWeek.MONDAY, filter, setOf(other, today))
        assertEquals(listOf(today), dates(TaskFilter.TODAY))
        assertEquals(listOf(today, other), dates(TaskFilter.ALL))
        assertEquals(7, dates(TaskFilter.WEEK).size)
        assertEquals(DayOfWeek.MONDAY, dates(TaskFilter.WEEK).first().dayOfWeek)
        assertTrue(today in dates(TaskFilter.WEEK))
    }

    // ---------- 任务归日 ----------

    @Test
    fun task_appearsOnlyOnTheDayOfItsPlannedStartEvenWhenDueTheNextDay() {
        val crossDay = task(
            id = 1,
            plannedStartAt = instant(today, 22),
            dueAt = instant(today.plusDays(1), 9),
        )

        assertEquals(listOf("task-1"), entriesOf(today, tasks = listOf(crossDay)).map { it.key })
        assertTrue(entriesOf(today.plusDays(1), tasks = listOf(crossDay)).isEmpty())
    }

    @Test
    fun task_withoutPlanUsesDueDateThenCreationDate() {
        val dueToday = task(id = 2, dueAt = instant(today, 18))
        val neverScheduled = task(id = 3)

        assertEquals(listOf("task-2"), entriesOf(today, tasks = listOf(dueToday)).map { it.key })
        // createdAt 定在 30 天前，所以既无计划也无截止的任务不会出现在今天。
        assertTrue(entriesOf(today, tasks = listOf(neverScheduled)).isEmpty())
        assertEquals(
            listOf("task-3"),
            entriesOf(today.minusDays(30), tasks = listOf(neverScheduled)).map { it.key },
        )
    }

    // ---------- 习惯 ----------

    @Test
    fun habit_appearsOnlyOnDaysTheRepeatRuleCovers() {
        val everyDay = habit(id = 1)
        val onlyMonday = habit(id = 2, repeat = Repeat.weekly(DayOfWeek.MONDAY))

        val keys = entriesOf(today, habits = listOf(everyDay, onlyMonday)).map { it.key }

        assertEquals(listOf("habit-1"), keys)
    }

    @Test
    fun archivedHabitIsNeverListed() {
        val archived = habit(id = 9, archived = true)

        assertTrue(entriesOf(today, habits = listOf(archived)).isEmpty())
    }

    @Test
    fun habit_isDoneWhenRecordedForThatExactDay() {
        val everyDay = habit(id = 1)
        val recorded = record(habitId = 1, date = today)

        val entry = entriesOf(today, habits = listOf(everyDay), records = listOf(recorded))
            .single() as HomeHabitEntry

        assertTrue(entry.done)
        // 昨天没有记录，不能因为今天勾了就显示已完成。
        val yesterday = entriesOf(today.minusDays(1), habits = listOf(everyDay), records = listOf(recorded))
            .single() as HomeHabitEntry
        assertFalse(yesterday.done)
    }

    // ---------- 日程 ----------

    @Test
    fun event_crossingMidnightShowsOnBothDays() {
        val late = event(
            id = 1,
            startAt = instant(today, 22),
            endAt = instant(today.plusDays(1), 2),
        )

        assertTrue(entriesOf(today, events = listOf(late)).isNotEmpty())
        assertTrue(entriesOf(today.plusDays(1), events = listOf(late)).isNotEmpty())
        assertTrue(entriesOf(today.plusDays(2), events = listOf(late)).isEmpty())
    }

    @Test
    fun repeatingEventIsShiftedOntoEveryMatchingDay() {
        val daily = event(
            id = 2,
            title = "站会",
            startAt = instant(today.minusDays(5), 9),
            endAt = instant(today.minusDays(5), 9).plusSeconds(15 * 60),
            repeat = Repeat.daily(),
        )

        val entry = entriesOf(today, events = listOf(daily)).single() as HomeEventEntry

        // 时刻沿用首次的 09:00，日期换成今天；旧实例本身那天也要照常出现。
        assertEquals(instant(today, 9), entry.startAt)
        assertTrue(entriesOf(today.minusDays(5), events = listOf(daily)).isNotEmpty())
        // 但重复规则不该把实例倒推回首次开始日之前。
        assertTrue(entriesOf(today.minusDays(6), events = listOf(daily)).isEmpty())
    }

    @Test
    fun zeroLengthEventStillOccupiesItsOwnDay() {
        val mark = event(id = 3, startAt = instant(today, 12), endAt = instant(today, 12))

        assertEquals(1, entriesOf(today, events = listOf(mark)).size)
        assertTrue(entriesOf(today.plusDays(1), events = listOf(mark)).isEmpty())
    }

    // ---------- 混排与排序 ----------

    @Test
    fun timelineKeepsCompletedItemsInTimeOrder() {
        val open = task(id = 1, plannedStartAt = instant(today, 15))
        val closed = task(
            id = 2,
            status = TaskStatus.DONE,
            plannedStartAt = instant(today, 9),
            completedAt = instant(today, 10),
        )

        val keys = entriesOf(today, tasks = listOf(closed, open)).map { it.key }

        assertEquals(listOf("task-2", "task-1"), keys)
    }

    @Test
    fun timedEntriesComeBeforeUntimedOnes() {
        val untimedUrgent = task(id = 1, priority = Priority.URGENT, createdAt = instant(today, 0))
        val timed = task(id = 2, plannedStartAt = instant(today, 20))

        val keys = entriesOf(today, tasks = listOf(untimedUrgent, timed)).map { it.key }

        assertEquals(listOf("task-2", "task-1"), keys)
    }

    @Test
    fun untimedTasksAreOrderedByPriority() {
        val low = task(id = 1, priority = Priority.LOW, createdAt = instant(today, 0))
        val urgent = task(id = 2, priority = Priority.URGENT, createdAt = instant(today, 0))

        val keys = entriesOf(today, tasks = listOf(low, urgent)).map { it.key }

        assertEquals(listOf("task-2", "task-1"), keys)
    }

    @Test
    fun entriesCarryCategoryForSubtitle() {
        val categorized = task(id = 1, dueAt = instant(today, 9)).copy(categoryId = 42L)

        assertEquals(42L, entriesOf(today, tasks = listOf(categorized)).single().categoryId)
    }

    @Test
    fun statusFilterSplitsFinishedAndUnfinished() {
        val openPlain = task(id = 1, dueAt = instant(today, 9))
        val openReminded = task(id = 2, dueAt = instant(today, 10), reminderAt = instant(today, 9, 45))
        val done = task(
            id = 3,
            status = TaskStatus.DONE,
            dueAt = instant(today, 11),
            completedAt = instant(today, 12),
        )
        val all = entriesOf(today, tasks = listOf(openPlain, openReminded, done))

        assertEquals(
            setOf("task-1", "task-2"),
            applyHomeFilter(all, TaskFilter.UNDONE).map { it.key }.toSet(),
        )
        assertEquals(
            listOf("task-3"),
            applyHomeFilter(all, TaskFilter.DONE).map { it.key },
        )
        assertEquals(all, applyHomeFilter(all, TaskFilter.ALL))
    }

    @Test
    fun emptyInputGivesEmptyOutput() {
        assertTrue(entriesOf(today).isEmpty())
    }
}
