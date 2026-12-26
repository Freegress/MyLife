package com.mylife.efficiency

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mylife.efficiency.data.local.AppDatabase
import com.mylife.efficiency.data.repository.RoomCategoryRepository
import com.mylife.efficiency.data.repository.RoomTaskRepository
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.domain.model.Priority
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 阶段 3 的仓库级仪器测试。
 *
 * 阶段 2 已经测过 DAO 的 SQL 行为，这里测的是"界面真正调用的那一层"：
 * 仓库方法 + Flow 观察 + 分类删除后任务不丢。阶段 3 的界面全靠这层工作，
 * 如果这层错了，界面看起来就会"点了没反应"。
 */
@RunWith(AndroidJUnit4::class)
class Stage3RepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var tasks: RoomTaskRepository
    private lateinit var categories: RoomCategoryRepository
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val now: Instant = Instant.parse("2026-03-10T02:00:00Z")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        tasks = RoomTaskRepository(db.taskDao())
        categories = RoomCategoryRepository(db.categoryDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun createAndObserve_newTaskShowsUpImmediately() = runBlocking {
        val id = tasks.create(sampleTask(title = "写周报"))
        val all = tasks.observeAll().first()
        assertEquals(1, all.size)
        assertEquals(id, all.single().id)
        assertEquals("写周报", all.single().title)
    }

    @Test
    fun setStatus_recordsCompletionTimeAndCanBeUndone() = runBlocking {
        val id = tasks.create(sampleTask(title = "回邮件"))
        tasks.setStatus(id, TaskStatus.DONE, now)
        val done = tasks.get(id)!!
        assertEquals(TaskStatus.DONE, done.status)
        assertEquals(now, done.completedAt)
        assertTrue(done.isCompleted)

        tasks.setStatus(id, TaskStatus.TODO, null)
        val reopened = tasks.get(id)!!
        assertEquals(TaskStatus.TODO, reopened.status)
        assertNull(reopened.completedAt)
    }

    @Test
    fun update_keepsIdentityButChangesFields() = runBlocking {
        val id = tasks.create(sampleTask(title = "旧标题"))
        val existing = tasks.get(id)!!
        tasks.update(
            existing.copy(
                title = "新标题",
                priority = Priority.URGENT,
                estimatedMinutes = 45,
                updatedAt = now.plusSeconds(60),
            ),
        )
        val updated = tasks.get(id)!!
        assertEquals(id, updated.id)
        assertEquals("新标题", updated.title)
        assertEquals(Priority.URGENT, updated.priority)
        assertEquals(45, updated.estimatedMinutes)
        assertEquals(1, tasks.count())
    }

    @Test
    fun deletingCategory_keepsTasksUncategorised() = runBlocking {
        val categoryId = categories.create(
            Category(
                name = "工作",
                colorArgb = CategoryPalette.MINT,
                sortOrder = 0,
                createdAt = now,
            ),
        )
        val keptId = tasks.create(sampleTask(title = "带分类", categoryId = categoryId))
        val looseId = tasks.create(sampleTask(title = "无分类"))

        assertNotNull(categories.get(categoryId))
        categories.delete(categoryId)

        assertEquals(0, categories.count())
        assertEquals(2, tasks.count())
        assertNull(tasks.get(keptId)!!.categoryId)
        assertNull(tasks.get(looseId)!!.categoryId)
        assertNotNull(tasks.get(keptId))
    }

    @Test
    fun categoryUpdate_renamesAndRecolours() = runBlocking {
        val id = categories.create(
            Category(name = "学习", colorArgb = CategoryPalette.AMBER, sortOrder = 3, createdAt = now),
        )
        val existing = categories.get(id)!!
        categories.update(
            existing.copy(name = "读书", colorArgb = CategoryPalette.ROSE, iconKey = "star"),
        )
        val updated = categories.observeAll().first().single()
        assertEquals("读书", updated.name)
        assertEquals(CategoryPalette.ROSE, updated.colorArgb)
        assertEquals("star", updated.iconKey)
        assertEquals(3, updated.sortOrder)
    }

    @Test
    fun observeDueToday_onlyReturnsTasksDueOnThatLocalDate() = runBlocking {
        val today = LocalDate.of(2026, 3, 10)
        val dueToday = today.atTime(18, 0).atZone(zone).toInstant()
        val dueTomorrow = today.plusDays(1).atTime(9, 0).atZone(zone).toInstant()
        tasks.create(sampleTask(title = "今天到期", dueAt = dueToday))
        tasks.create(sampleTask(title = "明天到期", dueAt = dueTomorrow))
        tasks.create(sampleTask(title = "没有截止"))

        val from = today.atStartOfDay(zone).toInstant()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant()
        val due = tasks.observeDueBetween(from, to).first()
        assertEquals(listOf("今天到期"), due.map { it.title })
    }

    private fun sampleTask(
        title: String,
        categoryId: Long? = null,
        dueAt: Instant? = null,
    ) = Task(
        title = title,
        createdAt = now,
        updatedAt = now,
        categoryId = categoryId,
        dueAt = dueAt,
    )
}
