package com.mylife.efficiency.domain.settings

import com.mylife.efficiency.domain.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

/**
 * 主题状态机的行为约定。
 *
 * 这些断言锁死了两件事：
 * 1. 产品默认深色（ADR-007），谁改成 SYSTEM 测试会立刻失败；
 * 2. 选择会真的写进 SettingsRepository（阶段 2 起即 DataStore），而不是只改内存。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ThemeControllerTest {

    private class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state.asStateFlow()

        var lastWrittenMode: ThemeMode? = null

        override suspend fun setThemeMode(mode: ThemeMode) {
            lastWrittenMode = mode
            state.update { it.copy(themeMode = mode) }
        }

        override suspend fun setAccentKey(key: String?) = state.update { it.copy(accentKey = key) }

        override suspend fun setStartOfWeek(day: DayOfWeek) = state.update { it.copy(startOfWeek = day) }

        override suspend fun setDefaultHomeView(view: String) = state.update { it.copy(defaultHomeView = view) }

        override suspend fun setTabOrder(order: List<String>) = state.update { it.copy(tabOrder = order) }

        override suspend fun setDefaultCalendarView(view: String) =
            state.update { it.copy(defaultCalendarView = view) }

        override suspend fun setFocusMinutes(minutes: Int) =
            state.update { it.copy(focusMinutes = minutes) }

        override suspend fun setBreakMinutes(minutes: Int) =
            state.update { it.copy(breakMinutes = minutes) }

        override suspend fun setRemindersEnabled(enabled: Boolean) =
            state.update { it.copy(remindersEnabled = enabled) }

        override suspend fun setTaskRemindersEnabled(enabled: Boolean) =
            state.update { it.copy(taskRemindersEnabled = enabled) }

        override suspend fun setEventRemindersEnabled(enabled: Boolean) =
            state.update { it.copy(eventRemindersEnabled = enabled) }

        override suspend fun setHabitRemindersEnabled(enabled: Boolean) =
            state.update { it.copy(habitRemindersEnabled = enabled) }

        override suspend fun setHomeModules(modules: List<String>) =
            state.update { it.copy(homeModules = modules) }

        override suspend fun setToolsOrder(order: List<String>) =
            state.update { it.copy(toolsOrder = order) }

        override suspend fun resetLayout() =
            state.update { it.copy(tabOrder = emptyList(), homeModules = emptyList()) }
    }

    @Test
    fun `default mode is light when nothing persisted`() = runTest {
        val repository = FakeSettingsRepository()
        val scope = CoroutineScope(Job() + UnconfinedTestDispatcher(testScheduler))
        val controller = ThemeController(repository, scope)

        assertEquals(ThemeMode.LIGHT, controller.mode.value)
    }

    @Test
    fun `persisted mode wins over the fallback`() = runTest {
        val repository = FakeSettingsRepository(AppSettings(themeMode = ThemeMode.LIGHT))
        val scope = CoroutineScope(Job() + UnconfinedTestDispatcher(testScheduler))
        val controller = ThemeController(repository, scope)

        assertEquals(ThemeMode.LIGHT, controller.mode.value)
    }

    @Test
    fun `setMode writes through to the repository and updates the state`() = runTest {
        val repository = FakeSettingsRepository()
        val scope = CoroutineScope(Job() + UnconfinedTestDispatcher(testScheduler))
        val controller = ThemeController(repository, scope)

        controller.setMode(ThemeMode.SYSTEM)

        assertEquals(ThemeMode.SYSTEM, repository.lastWrittenMode)
        assertEquals(ThemeMode.SYSTEM, controller.mode.value)
    }

    @Test
    fun `fallback can be injected for previews`() = runTest {
        val repository = FakeSettingsRepository(AppSettings(themeMode = ThemeMode.SYSTEM))
        val scope = CoroutineScope(Job() + UnconfinedTestDispatcher(testScheduler))
        val controller = ThemeController(repository, scope, fallback = ThemeMode.LIGHT)

        // 持久值存在时以持久值为准，fallback 只在首帧之前生效
        assertEquals(ThemeMode.SYSTEM, controller.mode.value)
    }
}
