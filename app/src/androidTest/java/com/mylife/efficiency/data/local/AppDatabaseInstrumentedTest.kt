package com.mylife.efficiency.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mylife.efficiency.data.repository.RoomCategoryRepository
import com.mylife.efficiency.data.repository.RoomHabitRecordRepository
import com.mylife.efficiency.data.repository.RoomHabitRepository
import com.mylife.efficiency.data.repository.RoomScheduleRepository
import com.mylife.efficiency.data.repository.RoomTaskRepository
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.CategoryType
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.HabitStatus
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import com.mylife.efficiency.domain.model.onDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 数据层的真机/内存数据库测试。
 *
 * 用 Room.inMemoryDatabaseBuilder：真实 SQLite 语义（外键、唯一索引、排序）
 * 都会真正生效，这是纯 JVM 假实现测不出来的部分。
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseInstrumentedTest {

    private lateinit var db: AppDatabase
    private lateinit var tasks: RoomTaskRepository
    private lateinit var categories: RoomCategoryRepository
    private lateinit var habits: RoomHabitRepository
    private lateinit var habitRecords: RoomHabitRecordRepository
    private lateinit var schedules: RoomScheduleRepository

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = Instant.parse("2026-10-29T12:00:00Z")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tasks = RoomTaskRepository(db.taskDao())
        categories = RoomCategoryRepository(db.categoryDao())
        habits = RoomHabitRepository(db.habitDao())
        habitRecords = RoomHabitRecordRepository(db.habitRecordDao())
        schedules = RoomScheduleRepository(db.scheduleDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun newCategory(name: String = "工作"): Long = categories.create(
        Category(name = name, type = CategoryType.TASK, createdAt = now),
    )

    private suspend fun newTask(
        title: String,
        priority: Priority = Priority.MEDIUM,
        dueAt: Instant? = null,
        categoryId: Long? = null,
        status: TaskStatus = TaskStatus.TODO,
    ): Long = tasks.create(
        Task(
            title = title,
            priority = priority,
            dueAt = dueAt,
            categoryId = categoryId,
            status = status,
            createdAt = now,
            updatedAt = now,
        ),
    )

    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun databaseHasCompleteMigrationChain() {
        assertEquals(AppDatabase.VERSION, db.openHelper.writableDatabase.version)
        assertEquals((1 until AppDatabase.VERSION).map { it to it + 1 },
            DatabaseMigrations.all.map { it.startVersion to it.endVersion })
    }

    @Test
    fun taskStyleMigrationPreservesOldRows() {
        val file = "migration-task-style-test.db"
        migrations.createDatabase(file, 4).apply {
            execSQL(
                """INSERT INTO tasks
                    (id,title,description,status,priority,created_at,updated_at,actual_seconds,repeat_kind,repeat_days_mask)
                    VALUES (7,'原任务','描述','DONE',3,10,20,30,'DAILY',0)""",
            )
            close()
        }
        migrations.runMigrationsAndValidate(file, 5, true, *DatabaseMigrations.all).apply {
            query("SELECT title,status,actual_seconds,icon_key,color_argb FROM tasks WHERE id=7").use {
                assertTrue(it.moveToFirst())
                assertEquals("原任务", it.getString(0))
                assertEquals("DONE", it.getString(1))
                assertEquals(30, it.getInt(2))
                assertTrue(it.isNull(3))
                assertTrue(it.isNull(4))
            }
            close()
        }
    }

    @Test
    fun migrateExistingCompletionsAndKeepSingleTasks() {
        val file = "migration-occurrences-test.db"
        migrations.createDatabase(file, 5).apply {
            listOf("DAILY", "NONE").forEachIndexed { i, kind ->
                execSQL(
                    """INSERT INTO tasks
                        (id,title,description,status,priority,created_at,updated_at,completed_at,actual_seconds,repeat_kind,repeat_days_mask)
                        VALUES (?, '之前的安排','描述','DONE',3,10,20,?,30,?,0)""",
                    arrayOf<Any>(i + 1, now.toEpochMilli(), kind),
                )
            }
            close()
        }
        migrations.runMigrationsAndValidate(file, 6, true, *DatabaseMigrations.all).apply {
            query("SELECT task_id,day,completed_at FROM task_occurrences").use {
                assertEquals(1, it.count)
                assertTrue(it.moveToFirst())
                assertEquals(1L, it.getLong(0))
                assertEquals(now.atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(), it.getLong(1))
                assertEquals(now.toEpochMilli(), it.getLong(2))
            }
            query("SELECT status,completed_at FROM tasks ORDER BY id").use {
                assertTrue(it.moveToFirst())
                assertEquals("TODO", it.getString(0))
                assertTrue(it.isNull(1))
                assertTrue(it.moveToNext())
                assertEquals("DONE", it.getString(0))
                assertEquals(now.toEpochMilli(), it.getLong(1))
            }
            close()
        }
    }

    @Test
    fun startOnlyAndIndependentRepeatDaysSurviveMovingAndReopening() = runTest {
        val zone = ZoneId.of("Asia/Shanghai")
        val day = now.atZone(zone).toLocalDate()
        val id = tasks.create(Task(title = "复习", createdAt = now, updatedAt = now,
            repeat = Repeat.daily(), plannedStartAt = now, reminderAt = now.minusSeconds(600)))
        val row = tasks.observePlanned().first().single()
        tasks.setOccurrenceDone(id, day, now)
        tasks.move(requireNotNull(row.onDate(day, zone)), now.plusSeconds(900), now)
        tasks.updatePriority(id, Priority.HIGH, now)
        val updated = tasks.observeAll().first().single()
        assertEquals(Priority.HIGH, updated.priority)
        val today = requireNotNull(updated.onDate(day, zone))
        val tomorrow = requireNotNull(updated.onDate(day.plusDays(1), zone))
        assertTrue(today.isCompleted)
        assertEquals(now.plusSeconds(300), today.reminderAt)
        assertFalse(tomorrow.isCompleted)
        assertEquals(now.plusSeconds(86400), tomorrow.plannedStartAt)
        assertEquals(1, tasks.completionStats(now.minusSeconds(1), now.plusSeconds(1)).done)
        tasks.setOccurrenceDone(id, day, null)
        val reopened = tasks.observePlanned().first().single().onDate(day, zone)!!
        assertFalse(reopened.isCompleted)
        assertEquals(now.plusSeconds(900), reopened.plannedStartAt)
        tasks.delete(id)
        assertTrue(db.taskDao().observeOccurrences().first().isEmpty())

        val flexible = Task(title = "灵活安排", createdAt = now, updatedAt = now, repeat = Repeat.daily())
        val flexibleId = tasks.create(flexible)
        assertTrue(tasks.observePlanned().first().isEmpty())
        tasks.move(flexible.copy(id = flexibleId).onDate(day, zone)!!, now, now)
        val timed = tasks.observePlanned().first().single()
        assertEquals(now, timed.onDate(day, zone)!!.plannedStartAt)
        assertNull(timed.onDate(day.plusDays(1), zone)!!.plannedStartAt)
    }

    @Test
    fun insertReadUpdateDeleteTask() = runTest {
        val id = newTask("写单元测试")
        assertEquals(1, tasks.count())

        val stored = tasks.get(id)
        assertNotNull(stored)
        assertEquals("写单元测试", stored!!.title)

        tasks.update(stored.copy(title = "写数据层测试", priority = Priority.HIGH))
        assertEquals("写数据层测试", tasks.get(id)!!.title)

        tasks.delete(id)
        assertNull(tasks.get(id))
        assertEquals(0, tasks.count())
    }

    @Test
    fun tasksAreOrderedByCompletionThenDueDateThenPriority() = runTest {
        newTask("已完成", dueAt = now.minusSeconds(3600), status = TaskStatus.DONE)
        newTask("无截止日-高", priority = Priority.HIGH)
        newTask("今天-低", priority = Priority.LOW, dueAt = now.plusSeconds(3600))
        newTask("今天-紧急", priority = Priority.URGENT, dueAt = now.plusSeconds(3600))
        newTask("更早截止", priority = Priority.LOW, dueAt = now.plusSeconds(60))

        val titles = tasks.observeAll().first().map { it.title }
        assertEquals(
            listOf("更早截止", "今天-紧急", "今天-低", "无截止日-高", "已完成"),
            titles,
        )
    }

    @Test
    fun deletingCategoryKeepsTasksAndClearsTheirCategory() = runTest {
        val categoryId = newCategory()
        val taskId = newTask("分类下的任务", categoryId = categoryId)
        assertEquals(categoryId, tasks.get(taskId)!!.categoryId)

        categories.delete(categoryId)

        val surviving = tasks.get(taskId)
        assertNotNull("任务不能因为删分类而消失", surviving)
        assertNull("任务应转为未分类", surviving!!.categoryId)
        assertEquals(0, categories.count())
    }

    @Test
    fun taskStatusChangeStampsCompletionTime() = runTest {
        val id = newTask("完成我")
        tasks.setStatus(id, TaskStatus.DONE, now)

        val stored = tasks.get(id)!!
        assertEquals(TaskStatus.DONE, stored.status)
        assertEquals(now.toEpochMilli(), stored.completedAt!!.toEpochMilli())
    }

    @Test
    fun habitRecordIsUniquePerDayAndUpsertKeepsId() = runTest {
        val habitId = habits.create(Habit(name = "喝水", repeat = Repeat.daily(), createdAt = now))
        val day = LocalDate.of(2026, 10, 29)

        val firstId = habitRecords.upsert(
            HabitRecord(habitId = habitId, date = day, value = 3.0, createdAt = now, updatedAt = now),
        )
        val secondId = habitRecords.upsert(
            HabitRecord(habitId = habitId, date = day, value = 8.0, createdAt = now, updatedAt = now),
        )

        assertEquals("同一天重复打卡必须更新同一行", firstId, secondId)
        val stored = habitRecords.get(habitId, day)!!
        assertEquals(8.0, stored.value, 0.0001)
        assertEquals(1, habitRecords.listForHabit(habitId, day, day).size)
    }

    @Test
    fun deletingHabitCascadesItsRecords() = runTest {
        val habitId = habits.create(Habit(name = "冥想", createdAt = now))
        val day = LocalDate.of(2026, 10, 28)
        habitRecords.upsert(HabitRecord(habitId = habitId, date = day, createdAt = now, updatedAt = now))

        habits.delete(habitId)

        assertNull(habitRecords.get(habitId, day))
        assertEquals(0, db.habitRecordDao().listByHabitBetween(habitId, 0, Long.MAX_VALUE).size)
    }

    @Test
    fun archivingHabitKeepsItOutOfActiveListButKeepsHistory() = runTest {
        val habitId = habits.create(Habit(name = "跑步", createdAt = now))

        habits.setArchived(habitId, archived = true)

        assertTrue(habits.observeActive().first().isEmpty())
        assertEquals(1, habits.observeAll().first().size)
        assertEquals(habitId, habits.observeAll().first().first().id)
    }

    @Test
    fun habitRecordStatusIsPersistedNotInferred() = runTest {
        val habitId = habits.create(Habit(name = "早睡", createdAt = now))
        val day = LocalDate.of(2026, 10, 27)
        habitRecords.upsert(
            HabitRecord(habitId = habitId, date = day, status = HabitStatus.SKIPPED, createdAt = now, updatedAt = now),
        )

        assertEquals(HabitStatus.SKIPPED, habitRecords.get(habitId, day)!!.status)
        assertEquals(0, habitRecords.countDone(habitId, day, day))
    }

    @Test
    fun flowObserversSeeWrites() = runTest {
        val initial = tasks.observeAll().first()
        assertTrue(initial.isEmpty())

        newTask("新任务")

        val after = tasks.observeAll().first()
        assertEquals(1, after.size)
        assertEquals("新任务", after.first().title)
    }

    @Test
    fun overlappingQueryReturnsCrossDayEntryOnBothDays() = runTest {
        // 22:00 -> 次日 02:00（Asia/Shanghai）
        val zone = ZoneId.of("Asia/Shanghai")
        val start = LocalDate.of(2026, 10, 29).atTime(22, 0).atZone(zone).toInstant()
        val end = LocalDate.of(2026, 10, 30).atTime(2, 0).atZone(zone).toInstant()
        schedules.create(ScheduleEntry(title = "夜间部署", startAt = start, endAt = end, createdAt = now))

        val day29Start = LocalDate.of(2026, 10, 29).atStartOfDay(zone).toInstant()
        val day29End = LocalDate.of(2026, 10, 30).atStartOfDay(zone).toInstant()
        val day30Start = LocalDate.of(2026, 10, 30).atStartOfDay(zone).toInstant()
        val day30End = LocalDate.of(2026, 10, 31).atStartOfDay(zone).toInstant()

        assertEquals(1, schedules.observeOverlapping(day29Start, day29End).first().size)
        assertEquals("跨天日程必须在次日也出现", 1, schedules.observeOverlapping(day30Start, day30End).first().size)
        assertTrue(schedules.observeOverlapping(day29Start, day29End).first().first().crossesDays(zone))
    }

    @Test
    fun deletingTaskKeepsScheduleEntryButClearsLink() = runTest {
        val taskId = newTask("被排期的任务")
        val entryId = schedules.create(
            ScheduleEntry(
                title = "写代码",
                startAt = now,
                endAt = now.plusSeconds(3600),
                taskId = taskId,
                createdAt = now,
            ),
        )

        tasks.delete(taskId)

        val entry = schedules.get(entryId)
        assertNotNull(entry)
        assertNull(entry!!.taskId)
        assertFalse(entry.title.isEmpty())
    }
}
