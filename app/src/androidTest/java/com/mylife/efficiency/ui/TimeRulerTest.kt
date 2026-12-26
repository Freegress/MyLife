package com.mylife.efficiency.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mylife.efficiency.data.local.AppDatabase
import com.mylife.efficiency.data.repository.RoomFocusRepository
import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import com.mylife.efficiency.ui.components.AppTimePickerDialog
import com.mylife.efficiency.ui.components.MinutePickerSheet
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimeRulerTest {
    @get:Rule val compose = createComposeRule()

    private fun setTick(unit: String, value: Int) {
        compose.onNodeWithContentDescription(unit).performSemanticsAction(SemanticsActions.SetProgress) {
            it(value.toFloat())
        }
    }

    @Test fun draftOnlyChangesOnConfirmation() {
        var saved = 25
        compose.setContent {
            EfficiencyTheme {
                MinutePickerSheet(
                    title = "专注时长", initial = saved, limits = 5..180, asTimer = true,
                    onDismiss = {}, onConfirm = { saved = it },
                )
            }
        }
        setTick("分钟", 999)
        compose.onNodeWithText("180:00").assertIsDisplayed()
        setTick("分钟", 15)
        compose.onNodeWithText("15:00").assertIsDisplayed()
        assertEquals(25, saved)
        compose.onNodeWithContentDescription("确定").performClick()
        compose.runOnIdle { assertEquals(15, saved) }
    }

    @Test fun cancelDoesNotOverwriteDraftSource() {
        var saved = 25
        compose.setContent {
            EfficiencyTheme {
                var open by remember { mutableStateOf(true) }
                if (open) MinutePickerSheet(
                    title = "专注时长", initial = saved, limits = 5..180, asTimer = true,
                    onDismiss = { open = false }, onConfirm = { saved = it },
                )
            }
        }
        setTick("分钟", 0)
        compose.onNodeWithText("05:00").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("05:00").assertDoesNotExist()
        assertEquals(25, saved)
    }

    @Test fun changeHourAndMinuteIndependently() {
        var time = LocalTime.of(9, 15)
        compose.setContent {
            EfficiencyTheme {
                AppTimePickerDialog(initial = time, onDismiss = {}, onConfirm = { time = it })
            }
        }
        setTick("小时", 23)
        compose.onNodeWithText("23:15").assertIsDisplayed()
        compose.onNodeWithText("分钟").performClick()
        setTick("分钟", 59)
        compose.onNodeWithText("23:59").assertIsDisplayed()
        compose.onNodeWithContentDescription("确定").performClick()
        compose.runOnIdle { assertEquals(LocalTime.of(23, 59), time) }
    }

    @Test fun updatingTargetPreservesSessionAndIgnoresHistory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java,
        ).build()
        try {
            val repo = RoomFocusRepository(db.focusDao())
            val start = Instant.parse("2026-01-12T03:00:00Z")
            for (status in listOf(FocusStatus.RUNNING, FocusStatus.PAUSED, FocusStatus.COMPLETED)) {
                val session = FocusSession(
                    startedAt = start, plannedSeconds = 1500, elapsedSeconds = 24L,
                    segmentStartedAt = if (status == FocusStatus.RUNNING) start.plusSeconds(30) else null,
                    status = status,
                )
                val id = repo.start(session)
                val changed = repo.updateTarget(id, 900)
                assertEquals(session.isActive, changed)
                assertEquals(
                    session.copy(id = id, plannedSeconds = if (changed) 900 else 1500),
                    repo.get(id),
                )
            }
        } finally {
            db.close()
        }
    }
}
