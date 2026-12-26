package com.mylife.efficiency.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mylife.efficiency.data.local.AppDatabase
import com.mylife.efficiency.data.repository.RoomCategoryRepository
import com.mylife.efficiency.data.repository.RoomTaskRepository
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.components.TaskRow
import com.mylife.efficiency.ui.screens.tasks.TaskEditorScreen
import com.mylife.efficiency.ui.screens.tasks.TaskEditorViewModel
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskCardTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val tasks = RoomTaskRepository(db.taskDao())
    private val categories = RoomCategoryRepository(db.categoryDao())
    private val clock = Clock.systemDefaultZone()
    private val today = LocalDate.now(clock)
    private lateinit var editor: TaskEditorViewModel

    @Before fun create() {
        runBlocking {
            categories.create(Category(name = "学习", iconKey = "star", colorArgb = CategoryPalette.AMBER, createdAt = clock.instant()))
        }
        editor = TaskEditorViewModel(tasks, categories, clock, 0L)
        compose.waitUntil(8_000) { editor.state.value.categories.isNotEmpty() }
    }

    @After fun close() {
        editor.viewModelScope.cancel()
        db.close()
    }

    private fun snapshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("taskPreviews") != "true") return
        compose.waitForIdle()
        android.os.SystemClock.sleep(480)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.cacheDir, "preview-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    private fun showEditor() {
        compose.setContent {
            EfficiencyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var show by remember { mutableStateOf(true) }
                    if (show) Dialog(onDismissRequest = { show = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)) {
                        TaskEditorScreen(0L, onBack = { show = false }, onOpenInCalendar = {}, viewModel = editor)
                    }
                }
            }
        }
    }

    @Test fun createWithStyleAndSchedule() {
        showEditor()
        compose.onNodeWithText("输入任务标题").assertIsDisplayed()
        snapshot("empty")
        compose.onNodeWithContentDescription("标题").performTextInput("读书半小时")
        compose.onNodeWithContentDescription("标题").performImeAction()
        compose.onNodeWithText("优先级 · 中").performClick()
        compose.onNodeWithText("优先级 · 高").assertExists()
        compose.onNodeWithText("分类").performClick()
        compose.onNodeWithText("学习").performClick()
        compose.onNodeWithContentDescription("薄荷绿").performClick()
        compose.onNodeWithContentDescription("heart").performClick()
        snapshot("style")
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("时间").performClick()
        compose.onNodeWithText("开始时间").performClick()
        compose.onNodeWithContentDescription("确定").performClick()
        compose.onNodeWithText("每天").performClick()
        snapshot("time")
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("今天 09:00 – 09:30 · 每天").assertIsDisplayed()
        compose.onNodeWithText("提醒").performClick()
        compose.onNodeWithText("开始前提醒").assertIsDisplayed()
        compose.onNodeWithText("10").performClick()
        compose.onNodeWithContentDescription("确定").performClick()
        snapshot("filled")
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(8_000) { editor.state.value.saved }
        val task = runBlocking { tasks.observeAll().first().single() }
        assertEquals("读书半小时", task.title)
        assertEquals("heart", task.iconKey)
        assertEquals(CategoryPalette.MINT, task.colorArgb)
        assertEquals(Priority.HIGH, task.priority)
        assertEquals(RepeatKind.DAILY, task.repeat.kind)
        assertEquals(task.plannedStartAt!!.minusSeconds(600), task.reminderAt)
        assertEquals(task.plannedStartAt!!.plusSeconds(1800), task.plannedEndAt)
        assertNotNull(task.categoryId)
        assertEquals("star", runBlocking { categories.get(task.categoryId!!) }!!.iconKey)
    }

    @Test fun cancelDoesNotCreateTask() {
        showEditor()
        compose.onNodeWithContentDescription("标题").performTextInput("取消测试")
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithContentDescription("标题").assertDoesNotExist()
        assertEquals(0, runBlocking { tasks.count() })
    }

    @Test fun taskRowToggleDoesNotOpenEditor() {
        var opened = false
        val now = Instant.now()
        val start = today.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant()
        val sample = Task(title = "阅读设计周刊", createdAt = now, updatedAt = now,
            iconKey = "star", plannedStartAt = start, plannedEndAt = start.plusSeconds(1800))
        compose.setContent {
            EfficiencyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column {
                        var done by remember { mutableStateOf(false) }
                        TaskRow(sample.copy(status = if (done) TaskStatus.DONE else TaskStatus.TODO), null,
                            today, onToggle = { done = !done }, onClick = { opened = true })
                        TaskRow(sample.copy(title = "下午慢跑", iconKey = "heart", colorArgb = CategoryPalette.MINT,
                            plannedStartAt = start.plusSeconds(21600), plannedEndAt = start.plusSeconds(25200)),
                            null, today, {}, {})
                        TaskRow(sample.copy(title = "整理项目文档", iconKey = "home", status = TaskStatus.DONE),
                            null, today, {}, {})
                    }
                }
            }
        }
        snapshot("rows")
        compose.onAllNodesWithContentDescription("标记完成")[0].performClick()
        compose.onAllNodesWithContentDescription("取消完成").assertCountEquals(2)
        assertFalse(opened)
        compose.onAllNodesWithContentDescription("取消完成")[0].performClick()
        compose.onAllNodesWithContentDescription("标记完成").assertCountEquals(2)
        compose.onNodeWithText("阅读设计周刊").performClick()
        assertTrue(opened)
    }
}
