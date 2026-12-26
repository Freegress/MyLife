package com.mylife.efficiency.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.SemanticsActions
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
import com.mylife.efficiency.data.repository.RoomHabitRecordRepository
import com.mylife.efficiency.data.repository.RoomHabitRepository
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.ui.screens.habits.*
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitCardTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val habits = RoomHabitRepository(db.habitDao())
    private val categories = RoomCategoryRepository(db.categoryDao())
    private val clock = Clock.systemDefaultZone()
    private val today = LocalDate.now(clock)
    private lateinit var editor: HabitEditorViewModel

    @Before fun create() {
        runBlocking {
            categories.create(Category(name = "学习", iconKey = "star", colorArgb = CategoryPalette.AMBER, createdAt = clock.instant()))
        }
        editor = HabitEditorViewModel(habits, categories, clock, 0L)
        compose.waitUntil(8_000) { editor.state.value.categories.isNotEmpty() }
    }

    @After fun close() {
        editor.viewModelScope.cancel()
        db.close()
    }

    private fun snapshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("habitPreviews") != "true") return
        compose.waitForIdle()
        android.os.SystemClock.sleep(480)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.cacheDir, "preview-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    private fun sampleList(): HabitListUiState {
        val now = Instant.now()
        val sample = listOf(
            Habit(id = 1, name = "晨间拉伸", iconKey = "heart", colorArgb = CategoryPalette.ROSE,
                reminderMinutesOfDay = 450, createdAt = today.minusDays(7).atStartOfDay(clock.zone).toInstant()),
            Habit(id = 2, name = "喝水", iconKey = "bell", colorArgb = CategoryPalette.BLUE,
                recordType = HabitRecordType.COUNT, targetValue = 8.0, unit = "杯", createdAt = now),
            Habit(id = 3, name = "阅读", iconKey = "star", colorArgb = CategoryPalette.AMBER,
                recordType = HabitRecordType.DURATION, targetValue = 30.0, unit = "分钟", createdAt = now),
        )
        val rows = sample.map { habit ->
            val record = HabitRecord(
                habitId = habit.id, date = today, createdAt = now, updatedAt = now,
                value = if (habit.id == 2L) 3.0 else 30.0, status = HabitStatus.DONE,
            )
            val days = habit.stripCells(if (habit.id == 1L) emptyMap() else mapOf(today to record), today)
            HabitRowState(habit, days, days.lastIndex)
        }
        return HabitListUiState(today, false, habitStripDates(today), rows)
    }

    private fun show(
        openEditor: Boolean,
        onOpen: (Long) -> Unit = {},
        onCheck: (Habit, HabitDayCell) -> Unit = { _, _ -> },
    ) {
        val list = sampleList()
        compose.setContent {
            EfficiencyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HabitListContent(list, {}, onOpen, onCheck, Modifier.statusBarsPadding())
                    var visible by remember { mutableStateOf(openEditor) }
                    if (visible) Dialog(onDismissRequest = { visible = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)) {
                        HabitEditorScreen(0L, onBack = { visible = false }, viewModel = editor)
                    }
                }
            }
        }
    }

    @Test fun createDurationHabitFromCard() {
        show(true)
        compose.onNodeWithText("输入习惯名称").assertIsDisplayed()
        snapshot("habit-empty")
        compose.onNodeWithContentDescription("习惯名称").performTextInput("晚间瑜伽")
        compose.onNodeWithContentDescription("习惯名称").performImeAction()
        compose.onNodeWithText("重复").performClick()
        compose.onNodeWithText("每周").performClick()
        val next = today.plusDays(1).dayOfWeek
        compose.onNodeWithText("一二三四五六日"[next.value - 1].toString()).performClick()
        snapshot("habit-repeat")
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("分类").performClick()
        compose.onNodeWithText("学习").performClick()
        compose.onNodeWithContentDescription("薄荷绿").performClick()
        compose.onNodeWithContentDescription("heart").performClick()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("目标").performClick()
        compose.onNodeWithText("时长").performClick()
        compose.onNodeWithText("30").performClick()
        compose.onNodeWithContentDescription("分钟").performSemanticsAction(SemanticsActions.SetProgress) { it(25f) }
        compose.onNodeWithContentDescription("确定").performClick()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("提醒").performClick()
        compose.onNodeWithContentDescription("小时").performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }
        compose.onNodeWithContentDescription("确定").performClick()
        compose.onNodeWithText("20:00").assertIsDisplayed()
        snapshot("habit-saved")
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(8_000) { editor.state.value.saved }
        val habit = runBlocking { habits.observeActive().first().single() }
        assertEquals("晚间瑜伽", habit.name)
        assertEquals("heart", habit.iconKey)
        assertEquals(CategoryPalette.MINT, habit.colorArgb)
        assertEquals(HabitRecordType.DURATION, habit.recordType)
        assertEquals(25.0, habit.targetValue, 0.0)
        assertEquals("分钟", habit.unit)
        assertEquals(1200, habit.reminderMinutesOfDay)
        assertEquals(Repeat.weekly(today.dayOfWeek, next), habit.repeat)
        assertNotNull(habit.categoryId)
    }

    @Test fun cancelDiscardsChanges() {
        show(true)
        compose.onNodeWithContentDescription("习惯名称").performTextInput("未保存的习惯")
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithContentDescription("习惯名称").assertDoesNotExist()
        assertTrue(runBlocking { habits.observeActive().first().isEmpty() })
    }

    @Test fun daysBeforeCreationCannotBeChecked() = runBlocking {
        val records = RoomHabitRecordRepository(db.habitRecordDao())
        val id = habits.create(Habit(name = "晨读", createdAt = clock.instant()))
        val habit = habits.get(id)!!
        val yesterday = today.minusDays(1)
        val cell = habit.stripCells(emptyMap(), today).first { it.date == yesterday }
        assertFalse(cell.enabled)
        assertEquals(HabitDayState.OFF_PLAN, cell.state)
        coroutineScope { HabitRecorder(records, clock, this).toggleCheck(habit, yesterday) }
        assertNull(records.get(id, yesterday))
    }

    @Test fun pastCheckInDoesNotChangeToday() = runBlocking {
        val records = RoomHabitRecordRepository(db.habitRecordDao())
        val id = habits.create(Habit(name = "拉伸", createdAt = today.minusDays(2).atStartOfDay(clock.zone).toInstant()))
        val habit = habits.get(id)!!
        val yesterday = today.minusDays(1)
        coroutineScope { HabitRecorder(records, clock, this).toggleCheck(habit, yesterday) }
        assertTrue(records.get(id, yesterday)!!.isDone)
        assertNull(records.get(id, today))
        coroutineScope { HabitRecorder(records, clock, this).toggleCheck(habit, yesterday) }
        assertNull(records.get(id, yesterday))
    }

    @Test fun listSeparatesCheckInFromDetailsAndHistory() {
        var opened = 0L
        var checked = 0L
        var date: LocalDate? = null
        show(false, onOpen = { opened = it }, onCheck = { habit, cell ->
            checked = habit.id
            date = cell.date
        })
        compose.onNodeWithText("3 / 8 杯 · 每天").assertIsDisplayed()
        snapshot("habit-list")
        compose.onNodeWithContentDescription("打卡").performClick()
        assertEquals(1L, checked)
        assertEquals(today, date)
        assertEquals(0L, opened)
        compose.onNodeWithText("喝水").performClick()
        assertEquals(2L, opened)
        compose.onAllNodesWithContentDescription("填写打卡记录")[0].performClick()
        assertEquals(2L, checked)
        compose.onNodeWithText("打卡记录").performClick()
        compose.onNodeWithText("晨间拉伸").assertExists()
        snapshot("habit-history")
        val day = today.minusDays(1)
        compose.onNodeWithContentDescription("打卡「晨间拉伸」· ${day.monthValue}月${day.dayOfMonth}日")
            .performScrollTo().performClick()
        assertEquals(day, date)
        compose.onNodeWithText("习惯列表").performClick()
        compose.onNodeWithContentDescription("打卡").assertExists()
    }
}
