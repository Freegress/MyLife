package com.mylife.efficiency.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mylife.efficiency.data.local.AppDatabase
import com.mylife.efficiency.data.repository.RoomFocusRepository
import com.mylife.efficiency.data.repository.RoomTaskRepository
import com.mylife.efficiency.data.settings.AnniversaryStore
import com.mylife.efficiency.data.settings.DataStoreSettingsRepository
import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.screens.focus.*
import com.mylife.efficiency.ui.screens.home.*
import com.mylife.efficiency.ui.screens.tools.*
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import java.io.File
import java.time.Clock
import java.time.Instant
import androidx.compose.ui.geometry.Offset
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlannerInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 22)
    private val zone = ZoneId.systemDefault()
    private val tempScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store = PreferenceDataStoreFactory.create(scope = tempScope) {
        File(context.cacheDir, "planner-${UUID.randomUUID()}.preferences_pb")
    }

    @After fun close() { tempScope.cancel() }

    private fun snapshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("agendaPreviews") != "true") return
        compose.waitForIdle()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.cacheDir, "preview-$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    private fun task(id: Long, title: String, hour: Int, priority: Priority, color: Long): Task {
        val at = today.atTime(hour, 0).atZone(zone).toInstant()
        return Task(id = id, title = title, priority = priority, createdAt = at, updatedAt = at, colorArgb = color,
            plannedStartAt = at, plannedEndAt = at.plusSeconds(2700))
    }

    @Test fun expandMonthAndChangeDatesAndFilters() {
        val tasks = listOf(
            task(1, "晨间跑步", 8, Priority.MEDIUM, 0xFFF88054).copy(status = TaskStatus.DONE),
            task(2, "复习英语单词", 10, Priority.HIGH, 0xFFFFBD6A).copy(repeat = Repeat.daily()),
            task(3, "整理项目笔记", 14, Priority.URGENT, 0xFF88D7BA),
            task(4, "准备明天的会议", 17, Priority.LOW, 0xFFAFB7F8),
        )
        val next = today.plusDays(1)
        val marked = tasks.map(::HomeTaskEntry)
        var checked: HomeDayEntry? = null
        var openedDates = false
        compose.setContent {
            var selected by remember { mutableStateOf(today) }
            EfficiencyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Agenda(HomeUiState(today, selected,
                        anniversaries = mapOf(next to listOf(Anniversary("旅行倒计时", next.toEpochDay()))),
                        entries = mapOf(today to marked, next to listOf(
                        HomeTaskEntry(tasks.last().copy(id = 5, title = "出发")),
                    ))), onSelect = { selected = it ?: today }, onOpen = {}, onCheck = { _, e -> checked = e },
                        onOpenAnniversaries = { openedDates = true },
                        clock = Clock.fixed(today.atTime(11, 15).atZone(zone).toInstant(), zone))
                }
            }
        }
        snapshot("timeline")
        compose.onNodeWithTag("agenda-calendar").performTouchInput { swipeDown() }
        compose.onNodeWithContentDescription("2026-12-01").assertIsDisplayed()
        snapshot("month")
        compose.onNodeWithContentDescription(next.toString()).performClick()
        compose.onNodeWithText("出发").assertIsDisplayed()
        compose.onNodeWithText("旅行倒计时").performClick()
        compose.runOnIdle { assertTrue(openedDates) }
        compose.onNodeWithTag("agenda-calendar").performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription("2026-12-01").assertDoesNotExist()
        compose.onNodeWithText("本周").performClick()
        compose.onNodeWithText("出发").assertExists()
        compose.onNodeWithText("今天").performClick()
        compose.onNodeWithText("出发").assertDoesNotExist()
        compose.onNodeWithText("已完成").performClick()
        compose.onNodeWithText("晨间跑步").assertIsDisplayed()
        compose.onNodeWithText("整理项目笔记").assertDoesNotExist()
        compose.onNodeWithContentDescription("取消完成").performClick()
        compose.runOnIdle { assertEquals(marked.first(), checked) }
        compose.onNodeWithText("未完成").performClick()
        compose.onNodeWithText("晨间跑步").assertDoesNotExist()
        compose.onNodeWithText("全部").performClick()
        compose.onNodeWithText("晨间跑步").assertIsDisplayed()
    }

    @Test fun quadrantsUsePriorityAndOpenTasks() {
        val tasks = listOf(
            task(1, "提交本周报告", 8, Priority.URGENT, 0L),
            task(2, "练习英语口语", 10, Priority.HIGH, 0L),
            task(3, "取快递", 12, Priority.MEDIUM, 0L),
            task(4, "整理书架", 16, Priority.LOW, 0L),
        )
        var created: Priority? = null
        var completed: Task? = null
        var opened: Long? = null
        compose.setContent {
            EfficiencyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    QuadrantGrid(pendingByPriority(tasks), { created = it }, { opened = it }, { completed = it })
                }
            }
        }
        snapshot("grid")
        compose.onNodeWithText("重要不紧急").performClick()
        compose.onNodeWithText("取快递").performClick()
        compose.onNodeWithContentDescription("标记完成 提交本周报告").performClick()
        compose.runOnIdle {
            assertEquals(Priority.HIGH, created)
            assertEquals(3L, opened)
            assertEquals(tasks.first(), completed)
        }
    }

    @Test fun anniversaryEditorPersistsAndDeletesOnlyTheSelectedRecord() {
        val repository = AnniversaryStore(store)
        val initial = listOf(
            Anniversary("第一次徒步", today.toEpochDay(), AnniversaryIcon.HEART),
            Anniversary("生日", today.plusDays(12).toEpochDay(), AnniversaryIcon.BIRTHDAY),
            Anniversary("旅行出发", today.plusDays(42).toEpochDay()),
        )
        runBlocking { initial.forEach { repository.save(it) } }
        compose.setContent {
            val dates by repository.entries.collectAsState(initial)
            EfficiencyTheme(themeMode = ThemeMode.DARK) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AnniversaryContent(AnniversaryList(today, dates.byProximity(today)), repository::save, repository::delete)
                }
            }
        }
        compose.onNodeWithText("42").assertIsDisplayed()
        snapshot("dates")
        compose.onNodeWithContentDescription("添加纪念日").performClick()
        compose.onNodeWithContentDescription("纪念日名称").performTextInput("见面")
        compose.onNodeWithContentDescription("纪念日名称").performImeAction()
        compose.onNodeWithText("日期").performClick()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(6000) { compose.onAllNodesWithText("见面").fetchSemanticsNodes().size == 1 &&
            compose.onAllNodesWithText("保存").fetchSemanticsNodes().isEmpty() }
        val saved = runBlocking { AnniversaryStore(store).entries.first().single { it.title == "见面" } }
        assertEquals(today, saved.date)
        compose.onNodeWithText("见面").performClick()
        compose.onNodeWithContentDescription("删除").performClick()
        compose.onNodeWithText("删除").performClick()
        compose.waitUntil(6000) { compose.onAllNodesWithText("见面").fetchSemanticsNodes().isEmpty() }
        assertEquals(initial.toSet(), runBlocking { repository.entries.first().toSet() })
    }

    @Test fun dragToChangeTimeAndSwipeDates() {
        val row = task(10, "拖动调时", 9, Priority.HIGH, 0xFFFFBD6A)
        var moved: Instant? = null
        var selected by mutableStateOf(today)
        var tapped = false
        compose.setContent {
            EfficiencyTheme {
                Agenda(HomeUiState(today, selected, entries = mapOf(today to listOf(HomeTaskEntry(row)))),
                    onSelect = { selected = it ?: today }, onOpen = { tapped = true },
                    onCheck = { _, _ -> }, onOpenAnniversaries = {}, onMove = { _, at -> moved = at })
            }
        }
        compose.onNodeWithTag("timeline-10").performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(0f, height * 0.45f))
            up()
        }
        compose.runOnIdle {
            assertFalse(tapped)
            assertTrue(requireNotNull(moved) > row.plannedStartAt!!)
        }
        val calendar = compose.onNodeWithTag("agenda-calendar")
        calendar.performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(today.plusWeeks(1), selected) }
        calendar.performTouchInput { swipeDown() }
        calendar.performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(today.plusWeeks(1).minusMonths(1), selected) }
    }

    @Test fun dropAcrossQuadrantsAndCancelOutside() {
        val row = task(4, "整理书架", 16, Priority.LOW, 0L)
        var moved: Priority? = null
        var opened = false
        compose.setContent {
            EfficiencyTheme {
                QuadrantGrid(pendingByPriority(listOf(row)), {}, { opened = true }, {}, { task, priority ->
                    assertEquals(4L, task.id)
                    moved = priority
                })
            }
        }
        val source = compose.onNodeWithTag("quadrant-task-4")
        val start = source.fetchSemanticsNode().boundsInRoot.center
        val target = compose.onNodeWithTag("quadrant-URGENT").fetchSemanticsNode().boundsInRoot.center
        source.performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(-start.x - 20f, 0f))
            up()
        }
        compose.runOnIdle { assertNull(moved) }
        source.performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(target - start)
            up()
        }
        compose.runOnIdle {
            assertEquals(Priority.URGENT, moved)
            assertFalse(opened)
        }
    }

    @Test fun expiredCountdownDoesNotCountTwoDaysOrStartAnotherBreak() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = RoomFocusRepository(db.focusDao())
        val started = Instant.parse("2026-12-22T04:00:00Z")
        val id = runBlocking { repo.start(FocusSession(startedAt = started, plannedSeconds = 300,
            segmentStartedAt = started)) }
        val vm = FocusViewModel(Clock.fixed(started.plusSeconds(46 * 3600L), zone), repo,
            RoomTaskRepository(db.taskDao()), DataStoreSettingsRepository(store))
        try {
            compose.setContent { EfficiencyTheme { FocusScreen(viewModel = vm) } }
            compose.waitUntil(8000) { vm.uiState.value.loaded && !vm.uiState.value.isActive }
            assertFalse(vm.uiState.value.breaking)
            val ended = runBlocking { repo.get(id)!! }
            assertEquals(300L, ended.elapsedSeconds)
            assertEquals(started.plusSeconds(300), ended.endedAt)
            assertEquals(FocusStatus.COMPLETED, ended.status)
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }

    @Test fun countdownSettlesAtDeadlineAndUsesOnlyRemainingRest() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = RoomFocusRepository(db.focusDao())
        val now = Instant.parse("2026-12-22T04:00:00Z")
        val started = now.minusSeconds(325)
        val id = runBlocking { repo.start(FocusSession(startedAt = started, plannedSeconds = 300,
            segmentStartedAt = started)) }
        val vm = FocusViewModel(Clock.fixed(now, zone), repo, RoomTaskRepository(db.taskDao()), DataStoreSettingsRepository(store))
        try {
            compose.setContent { EfficiencyTheme { FocusScreen(viewModel = vm) } }
            compose.waitUntil(8000) { vm.uiState.value.loaded && vm.uiState.value.breaking }
            compose.runOnIdle { assertEquals(275L, vm.uiState.value.breakRemainingSeconds) }
            val ended = runBlocking { repo.get(id)!! }
            assertEquals(300L, ended.elapsedSeconds)
            assertEquals(started.plusSeconds(300), ended.endedAt)
            assertEquals(FocusStatus.COMPLETED, ended.status)
            assertNull(runBlocking { repo.active() })
            compose.onNodeWithText("04:35").assertIsDisplayed()
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }

    @Test fun countUpPausesResumesAndPersistsWithoutTarget() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = RoomFocusRepository(db.focusDao())
        val vm = FocusViewModel(Clock.systemUTC(), repo, RoomTaskRepository(db.taskDao()), DataStoreSettingsRepository(store))
        try {
            compose.setContent { EfficiencyTheme { FocusScreen(viewModel = vm) } }
            compose.waitUntil(8000) { vm.uiState.value.loaded }
            compose.onNodeWithText("正计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.countUp }
            compose.onNodeWithText("00:00").assertIsDisplayed()
            compose.onNodeWithText("开始专注").performClick()
            compose.waitUntil(8000) { vm.uiState.value.elapsedSeconds >= 1L }
            compose.onNodeWithText("倒计时").assertIsEnabled()
            compose.onNodeWithText("放弃这一轮").assertDoesNotExist()
            compose.onNodeWithText("暂停").performClick()
            compose.waitUntil(4000) { vm.uiState.value.phase == FocusPhase.PAUSED }
            val paused = runBlocking { repo.active()!! }
            assertNull(paused.plannedSeconds)
            assertNull(paused.segmentStartedAt)
            compose.onNodeWithText("倒计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.plannedSeconds == 1500 }
            assertEquals(paused.copy(plannedSeconds = 1500), runBlocking { repo.active() })
            compose.runOnIdle { vm.setFocusMinutes(7, paused.id) }
            compose.waitUntil(4000) { vm.uiState.value.plannedSeconds == 420 }
            compose.onNodeWithText("正计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.countUp }
            assertEquals(paused, runBlocking { repo.active() })
            compose.onNodeWithText("倒计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.plannedSeconds == 420 }
            compose.onNodeWithText("正计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.countUp }
            snapshot("count-up")
            compose.onNodeWithText("继续").performClick()
            compose.waitUntil(6000) { vm.uiState.value.elapsedSeconds > paused.elapsedSeconds }
            compose.onNodeWithContentDescription("结束这一轮").performClick()
            compose.waitUntil(4000) { !vm.uiState.value.isActive }
            val finished = runBlocking { repo.get(paused.id)!! }
            assertEquals(FocusStatus.COMPLETED, finished.status)
            assertTrue(finished.elapsedSeconds > paused.elapsedSeconds)
            compose.onNodeWithText("倒计时").performClick()
            compose.waitUntil(4000) { vm.uiState.value.plannedSeconds == 1500 }
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }
}
