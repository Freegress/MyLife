package com.mylife.efficiency.domain.reminder

import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecordType
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskOccurrence
import com.mylife.efficiency.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 提醒计划的纯函数口径。
 *
 * 这里全部用固定时区 + 固定"现在"，不碰系统时钟——提醒这种东西一旦依赖真实时间，
 * 测试在跨零点或夏令时切换时就会飘。
 */
class ReminderPlanTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val now: Instant = LocalDate.of(2026, 10, 30).atTime(10, 0).atZone(zone).toInstant()
    private val settings = AppSettings()

    private fun task(
        id: Long = 1L,
        reminderAt: Instant? = null,
        status: TaskStatus = TaskStatus.TODO,
        repeat: Repeat = Repeat.none,
    ) = Task(
        id = id,
        title = "任务$id",
        status = status,
        createdAt = now,
        updatedAt = now,
        repeat = repeat,
        reminderAt = reminderAt,
    )

    private fun event(
        id: Long = 100L,
        startAt: Instant,
        reminderAt: Instant? = null,
        repeat: Repeat = Repeat.none,
    ) = ScheduleEntry(
        id = id,
        title = "日程$id",
        startAt = startAt,
        endAt = startAt.plusSeconds(3600),
        repeat = repeat,
        createdAt = now,
        reminderAt = reminderAt,
    )

    private fun habit(
        id: Long = 200L,
        minutesOfDay: Int? = null,
        archived: Boolean = false,
        repeat: Repeat = Repeat.daily(),
    ) = Habit(
        id = id,
        name = "习惯$id",
        recordType = HabitRecordType.CHECK,
        repeat = repeat,
        archived = archived,
        createdAt = now,
        reminderMinutesOfDay = minutesOfDay,
    )

    private fun plan(
        tasks: List<Task> = emptyList(),
        events: List<ScheduleEntry> = emptyList(),
        habits: List<Habit> = emptyList(),
        settings: AppSettings = this.settings,
    ) = planReminders(
        tasks = tasks,
        events = events,
        habits = habits,
        settings = settings,
        now = now,
        zone = zone,
    )

    @Test
    fun `总开关关闭时一条都不排`() {
        val result = plan(
            tasks = listOf(task(reminderAt = now.plusSeconds(3600))),
            settings = AppSettings(remindersEnabled = false),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `关掉任务提醒后只剩日程`() {
        val result = plan(
            tasks = listOf(task(reminderAt = now.plusSeconds(600))),
            events = listOf(event(startAt = now.plusSeconds(3600), reminderAt = now.plusSeconds(3600))),
            settings = AppSettings(taskRemindersEnabled = false),
        )
        assertEquals(1, result.size)
        assertEquals(ReminderKind.EVENT, result.first().kind)
    }

    @Test
    fun `已完成的任务不排提醒`() {
        val result = plan(
            tasks = listOf(
                task(id = 1L, reminderAt = now.plusSeconds(600), status = TaskStatus.DONE),
            ),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `过期的一次性提醒被丢弃`() {
        val result = plan(tasks = listOf(task(reminderAt = now.minusSeconds(60))))
        assertTrue(result.isEmpty())
    }

    @Test
    fun completedDaySkippedAndTomorrowUsesItsOwnStart() {
        val date = now.atZone(zone).toLocalDate()
        val next = now.plusSeconds(86400 + 7200)
        val daily = task(reminderAt = now.plusSeconds(3300), repeat = Repeat.daily()).copy(
            plannedStartAt = now.plusSeconds(3600),
            occurrences = mapOf(date to TaskOccurrence(completedAt = now),
                date.plusDays(1) to TaskOccurrence(startAt = next)),
        )
        assertEquals(next.minusSeconds(300), plan(tasks = listOf(daily)).single().triggerAt)
    }

    @Test
    fun `未来的一次性提醒保留原时刻`() {
        val trigger = now.plusSeconds(1800)
        val result = plan(tasks = listOf(task(reminderAt = trigger)))
        assertEquals(1, result.size)
        assertEquals(trigger, result.first().triggerAt)
    }

    @Test
    fun `重复日程顺延到未来符合规则的那一天`() {
        // 基准时刻在昨天，规则是每天，所以下一次触发应是"今天同一时刻"之后的第一天。
        val base = LocalDate.of(2026, 10, 29).atTime(10, 0).atZone(zone).toInstant()
        val result = plan(
            events = listOf(
                event(startAt = base.plusSeconds(0), reminderAt = base, repeat = Repeat.daily()),
            ),
        )
        assertEquals(1, result.size)
        val expectedDay = LocalDate.of(2026, 10, 31)
        assertEquals(
            expectedDay.atTime(10, 0).atZone(zone).toInstant(),
            result.first().triggerAt,
        )
        assertTrue(result.first().repeatsDaily)
    }

    @Test
    fun `每周重复只在选中的星期上触发`() {
        // 2026-10-30 是周五；只选了周一，下一次应是 11-02。
        val base = LocalDate.of(2026, 10, 26).atTime(9, 0).atZone(zone).toInstant()
        val result = plan(
            events = listOf(
                event(
                    startAt = base,
                    reminderAt = base,
                    repeat = Repeat.weekly(java.time.DayOfWeek.MONDAY),
                ),
            ),
        )
        assertEquals(
            LocalDate.of(2026, 11, 2).atTime(9, 0).atZone(zone).toInstant(),
            result.first().triggerAt,
        )
    }

    @Test
    fun `习惯今天时刻未到就排今天`() {
        val nine = LocalTime.of(9, 0)
        val result = plan(habits = listOf(habit(minutesOfDay = 12 * 60)))
        assertEquals(
            LocalDate.of(2026, 10, 30).atTime(12, 0).atZone(zone).toInstant(),
            result.first().triggerAt,
        )
        assertTrue(result.first().repeatsDaily)
        assertEquals(12 * 60, result.first().minutesOfDay)
    }

    @Test
    fun `习惯今天时刻已过就排明天`() {
        val result = plan(habits = listOf(habit(minutesOfDay = 8 * 60)))
        assertEquals(
            LocalDate.of(2026, 10, 31).atTime(8, 0).atZone(zone).toInstant(),
            result.first().triggerAt,
        )
    }

    @Test
    fun `归档的习惯不排提醒`() {
        val result = plan(habits = listOf(habit(minutesOfDay = 12 * 60, archived = true)))
        assertTrue(result.isEmpty())
    }

    @Test
    fun `结果按触发时间升序`() {
        val result = plan(
            tasks = listOf(task(id = 1L, reminderAt = now.plusSeconds(7200))),
            events = listOf(event(startAt = now.plusSeconds(1800), reminderAt = now.plusSeconds(1800))),
            habits = listOf(habit(minutesOfDay = 11 * 60)),
        )
        assertEquals(3, result.size)
        val triggers = result.map { it.triggerAt }
        assertEquals(triggers.sorted(), triggers)
        assertEquals(ReminderKind.EVENT, result.first().kind)
    }
}
