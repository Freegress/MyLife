package com.mylife.efficiency.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mylife.efficiency.domain.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.DayOfWeek

/**
 * 偏好仓库测试：走真实 DataStore（临时目录），不 mock。
 * 重点验证默认值、写入后能读回、以及"加一个偏好项不影响其它项"。
 */
@RunWith(AndroidJUnit4::class)
class DataStoreSettingsRepositoryInstrumentedTest {

    private lateinit var scope: CoroutineScope
    private lateinit var job: Job
    private lateinit var file: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: DataStoreSettingsRepository

    @Before
    fun setUp() {
        val dir = File(System.getProperty("java.io.tmpdir"), "efficiency-settings-test")
        dir.mkdirs()
        file = File(dir, "settings-" + System.nanoTime() + ".preferences_pb")
        job = Job()
        scope = CoroutineScope(job)
        dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        repository = DataStoreSettingsRepository(dataStore)
    }

    @After
    fun tearDown() = runTest {
        job.cancelAndJoin()
        file.delete()
    }

    @Test
    fun defaultsMatchProductDecisions() = runTest {
        val settings = repository.settings.first()

        assertEquals(ThemeMode.LIGHT, settings.themeMode)
        assertEquals(DayOfWeek.MONDAY, settings.startOfWeek)
        assertEquals("home", settings.defaultHomeView)
        assertNull(settings.accentKey)
        assertEquals(emptyList<String>(), settings.tabOrder)
    }

    @Test
    fun writtenValuesAreReadBack() = runTest {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setStartOfWeek(DayOfWeek.SUNDAY)
        repository.setDefaultHomeView("calendar")
        repository.setTabOrder(listOf("Home", "Calendar", "Tasks"))

        val settings = repository.settings.first()
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(DayOfWeek.SUNDAY, settings.startOfWeek)
        assertEquals("calendar", settings.defaultHomeView)
        assertEquals(listOf("Home", "Calendar", "Tasks"), settings.tabOrder)
    }

    @Test
    fun accentKeyCanBeCleared() = runTest {
        repository.setAccentKey("amber")
        assertEquals("amber", repository.settings.first().accentKey)

        repository.setAccentKey(null)
        assertNull(repository.settings.first().accentKey)
    }
}
