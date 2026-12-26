package com.mylife.efficiency.ui.screens.tasks

import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 任务筛选口径的单元测试。
 *
 * 这里固定时区 Asia/Shanghai、固定"现在"为 2026-03-10 12:00（**周二**，所在 ISO 周是
 * 03-09 周一 → 03-15 周日），让"今天""本周""逾期""跨日""跨周"这些边界变成可重复的断言，
 * 而不是靠真机手点。日期选周二是有意的：周初之前、周末之后都有空间可以取反例。
 *
 * 口径本身写在 [matchesFilter] / [matchesKind] 的注释里；改口径先改注释，再改这里。
 */
class TaskFilteringTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val today: LocalDate = LocalDate.of(2026, 3, 10)
    private val now: Instant = today.atTime(12, 0).atZone(zone).toInstant()

    /** 本周一 / 本周日，供"本周"用例取边界。 */
    private val monday: LocalDate = LocalDate.of(2026, 3, 9)
    private val sunday: LocalDate = LocalDate.of(2026, 3, 15)

    private fun instant(date: LocalDate, hour: Int, minute: Int = 0): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()

    private fun task(
        title: String = "任务",
        status: TaskStatus = TaskStatus.TODO,
        description: String = "",
        dueAt: Instant? = null,
        plannedStartAt: Instant? = null,
        completedAt: Instant? = null,
        repeat: Repeat = Repeat.none,
        reminderAt: Instant? = null,
    ) = Task(
        title = title,
        description = description,
        status = status,
        createdAt = instant(today.minusDays(3), 9),
        updatedAt = instant(today.minusDays(3), 9),
        dueAt = dueAt,
        plannedStartAt = plannedStartAt,
        completedAt = completedAt,
        repeat = repeat,
        reminderAt = reminderAt,
    )

    private fun matches(task: Task, filter: TaskFilter): Boolean =
        matchesFilter(task, filter, today, zone)

    // ---------- 全部 ----------

    @Test
    fun all_keepsEveryTaskIncludingCompleted() {
        assertTrue(matches(task(), TaskFilter.ALL))
        assertTrue(matches(task(status = TaskStatus.DONE), TaskFilter.ALL))
        assertTrue(matches(task(dueAt = instant(today.plusDays(40), 9)), TaskFilter.ALL))
    }

    // ---------- 今天 ----------

    @Test
    fun today_dueLaterToday_counts() {
        assertTrue(matches(task(dueAt = instant(today, 21, 0)), TaskFilter.TODAY))
    }

    @Test
    fun today_dueEarlierToday_stillCounts() {
        // 09:00 已经过去了，但"今天"只看日历日、不看时刻：一早上就该做的事不该从今天的列表里消失。
        assertTrue(matches(task(dueAt = instant(today, 9, 0)), TaskFilter.TODAY))
    }

    @Test
    fun today_plannedStartToday_countsEvenWithoutDueDate() {
        assertTrue(matches(task(plannedStartAt = instant(today, 15, 0)), TaskFilter.TODAY))
    }

    @Test
    fun today_excludesYesterdayAndTomorrow() {
        assertFalse(matches(task(dueAt = instant(today.minusDays(1), 23, 0)), TaskFilter.TODAY))
        assertFalse(matches(task(dueAt = instant(today.plusDays(1), 0, 30)), TaskFilter.TODAY))
    }

    @Test
    fun today_usesLocalDateBoundary_notUtcDate() {
        // 2026-03-10T16:30Z = 上海 2026-03-11 00:30 → 明天，不属于今天。
        assertFalse(matches(task(dueAt = Instant.parse("2026-03-10T16:30:00Z")), TaskFilter.TODAY))
        // 2026-03-09T16:30Z = 上海 2026-03-10 00:30 → 今天。
        assertTrue(matches(task(dueAt = Instant.parse("2026-03-09T16:30:00Z")), TaskFilter.TODAY))
    }

    @Test
    fun today_includesCompletedTasks() {
        val done = task(
            status = TaskStatus.DONE,
            dueAt = instant(today, 10, 0),
            completedAt = instant(today, 10, 5),
        )
        assertTrue(matches(done, TaskFilter.TODAY))
        assertTrue(matches(done, TaskFilter.DONE))
    }

    @Test
    fun today_taskWithoutAnyTime_isNotToday() {
        // 没有排期的任务按创建日归档，这条创建于三天前。
        assertFalse(matches(task(), TaskFilter.TODAY))
    }

    // ---------- 本周 ----------

    @Test
    fun week_includesMondayThroughSundayOfCurrentIsoWeek() {
        assertTrue(matches(task(dueAt = instant(monday, 8, 0)), TaskFilter.WEEK))
        assertTrue(matches(task(dueAt = instant(today, 20, 0)), TaskFilter.WEEK))
        assertTrue(matches(task(dueAt = instant(sunday, 23, 30)), TaskFilter.WEEK))
    }

    @Test
    fun week_excludesDaysOutsideTheWeek_evenIfOnlyOneDayAway() {
        // 周日 → 周一 只差一天，但已经跨周：这正是"本周"和"未来 7 天"的分界。
        assertFalse(matches(task(dueAt = instant(monday.minusDays(1), 20, 0)), TaskFilter.WEEK))
        assertFalse(matches(task(dueAt = instant(sunday.plusDays(1), 8, 0)), TaskFilter.WEEK))
    }

    @Test
    fun week_usesPlannedStartTooAndIgnoresHour() {
        assertTrue(matches(task(plannedStartAt = instant(sunday, 23, 59)), TaskFilter.WEEK))
        assertTrue(matches(task(plannedStartAt = instant(monday, 0, 1)), TaskFilter.WEEK))
    }

    @Test
    fun week_includesCompletedTasks() {
        val done = task(
            status = TaskStatus.DONE,
            dueAt = instant(today, 10, 0),
            completedAt = instant(today, 11, 0),
        )
        assertTrue(matches(done, TaskFilter.WEEK))
    }

    @Test
    fun week_taskWithoutAnyTime_isNotInThisWeek() {
        assertFalse(matches(task(), TaskFilter.WEEK))
    }

    @Test
    fun weekStart_isTheMondayOfTheIsoWeek() {
        assertEquals(monday, weekStart(today))
        assertEquals(monday, weekStart(monday))
        assertEquals(monday, weekStart(sunday))
        // 跨年也要落在同一周：2026-01-01 是周四，本周一为 2025-12-29。
        assertEquals(LocalDate.of(2025, 12, 29), weekStart(LocalDate.of(2026, 1, 1)))
    }

    // ---------- 已完成 / 未完成 ----------

    @Test
    fun done_onlyDependsOnStatus_notOnCompletionDate() {
        assertTrue(matches(task(status = TaskStatus.DONE), TaskFilter.DONE))
        assertTrue(
            matches(
                task(status = TaskStatus.DONE, completedAt = instant(today.minusDays(30), 8)),
                TaskFilter.DONE,
            ),
        )
        assertFalse(matches(task(status = TaskStatus.DOING), TaskFilter.DONE))
    }

    @Test
    fun undone_isTheComplementOfDone() {
        assertTrue(matches(task(), TaskFilter.UNDONE))
        assertTrue(matches(task(status = TaskStatus.DOING), TaskFilter.UNDONE))
        assertFalse(matches(task(status = TaskStatus.DONE), TaskFilter.UNDONE))
    }

    // ---------- 单次 / 重复分栏 ----------

    @Test
    fun kind_singleHoldsNonRepeatingTasks() {
        assertTrue(matchesKind(task(), TaskKindTab.SINGLE))
        assertFalse(matchesKind(task(repeat = Repeat.daily()), TaskKindTab.SINGLE))
    }

    @Test
    fun kind_repeatingHoldsDailyAndWeeklyTasks() {
        assertTrue(matchesKind(task(repeat = Repeat.daily()), TaskKindTab.REPEATING))
        assertTrue(
            matchesKind(
                task(repeat = Repeat.weekly(java.time.DayOfWeek.TUESDAY)),
                TaskKindTab.REPEATING,
            ),
        )
        assertFalse(matchesKind(task(), TaskKindTab.REPEATING))
    }

    @Test
    fun kind_ignoresStatus_completedRepeatingTaskStaysInTheRepeatingTab() {
        val doneRepeating = task(status = TaskStatus.DONE, repeat = Repeat.daily())
        assertTrue(matchesKind(doneRepeating, TaskKindTab.REPEATING))
    }

    @Test
    fun fivePlanFilters() {
        assertEquals(listOf("ALL", "TODAY", "WEEK", "DONE", "UNDONE"), TaskFilter.entries.map { it.name })
    }

    // ---------- 组合 ----------

    @Test
    fun kindAndFilterCompose_likeTheViewModelDoes() {
        val tasks = listOf(
            task(title = "今天到期-写周报", dueAt = instant(today, 20, 0)),
            task(title = "今天到期-买菜", dueAt = instant(today, 19, 0)),
            task(title = "明天-写周报", dueAt = instant(today.plusDays(1), 20, 0)),
            task(title = "今天到期-写周报-重复", dueAt = instant(today, 20, 0), repeat = Repeat.daily()),
        )
        val visible = tasks
            .filter { task -> matchesKind(task, TaskKindTab.SINGLE) }
            .filter { task -> matches(task, TaskFilter.TODAY) }
        assertEquals(listOf("今天到期-写周报", "今天到期-买菜"), visible.map { it.title })
    }
}
