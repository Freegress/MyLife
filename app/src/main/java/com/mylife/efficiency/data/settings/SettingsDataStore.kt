package com.mylife.efficiency.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.settings.SettingsRepository
import com.mylife.efficiency.domain.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.DayOfWeek

/** 进程内唯一的偏好存储，文件名 settings.preferences_pb。 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * DataStore 实现的偏好仓库。
 *
 * 只存偏好，不存业务记录。读取遇到损坏文件时回落到空偏好并保留后续写入，
 * 不抛给调用方——偏好丢失可以接受，崩溃不可以。
 *
 * 每个新键都必须有回退值（`?: AppSettings().xxx`），
 * 这样旧版本的偏好文件升级后不会漏项（见 ADR-016）。
 */
class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { prefs ->
            val defaults = AppSettings()
            AppSettings(
                themeMode = prefs[Keys.THEME_MODE].toThemeMode(),
                accentKey = prefs[Keys.ACCENT_KEY],
                startOfWeek = prefs[Keys.START_OF_WEEK].toDayOfWeek(),
                defaultHomeView = prefs[Keys.DEFAULT_HOME_VIEW] ?: defaults.defaultHomeView,
                defaultCalendarView = prefs[Keys.DEFAULT_CALENDAR_VIEW]
                    ?: defaults.defaultCalendarView,
                tabOrder = prefs[Keys.TAB_ORDER].toNameList(),
                focusMinutes = (prefs[Keys.FOCUS_MINUTES] ?: defaults.focusMinutes)
                    .coerceIn(AppSettings.MIN_FOCUS_MINUTES, AppSettings.MAX_FOCUS_MINUTES),
                breakMinutes = (prefs[Keys.BREAK_MINUTES] ?: defaults.breakMinutes)
                    .coerceIn(AppSettings.MIN_BREAK_MINUTES, AppSettings.MAX_BREAK_MINUTES),
                remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: defaults.remindersEnabled,
                taskRemindersEnabled = prefs[Keys.TASK_REMINDERS_ENABLED]
                    ?: defaults.taskRemindersEnabled,
                eventRemindersEnabled = prefs[Keys.EVENT_REMINDERS_ENABLED]
                    ?: defaults.eventRemindersEnabled,
                habitRemindersEnabled = prefs[Keys.HABIT_REMINDERS_ENABLED]
                    ?: defaults.habitRemindersEnabled,
                homeModules = prefs[Keys.HOME_MODULES].toNameList(),
                toolsOrder = prefs[Keys.TOOLS_ORDER].toNameList(),
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setAccentKey(key: String?) {
        dataStore.edit { prefs ->
            if (key == null) prefs.remove(Keys.ACCENT_KEY) else prefs[Keys.ACCENT_KEY] = key
        }
    }

    override suspend fun setDefaultCalendarView(view: String) {
        dataStore.edit { it[Keys.DEFAULT_CALENDAR_VIEW] = view }
    }

    override suspend fun setStartOfWeek(day: DayOfWeek) {
        dataStore.edit { it[Keys.START_OF_WEEK] = day.name }
    }

    override suspend fun setDefaultHomeView(view: String) {
        dataStore.edit { it[Keys.DEFAULT_HOME_VIEW] = view }
    }

    override suspend fun setTabOrder(order: List<String>) {
        dataStore.edit { it[Keys.TAB_ORDER] = order.joinToString(separator = ",") }
    }

    override suspend fun setFocusMinutes(minutes: Int) {
        dataStore.edit {
            it[Keys.FOCUS_MINUTES] = minutes.coerceIn(
                AppSettings.MIN_FOCUS_MINUTES,
                AppSettings.MAX_FOCUS_MINUTES,
            )
        }
    }

    override suspend fun setBreakMinutes(minutes: Int) {
        dataStore.edit {
            it[Keys.BREAK_MINUTES] = minutes.coerceIn(
                AppSettings.MIN_BREAK_MINUTES,
                AppSettings.MAX_BREAK_MINUTES,
            )
        }
    }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    override suspend fun setTaskRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.TASK_REMINDERS_ENABLED] = enabled }
    }

    override suspend fun setEventRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.EVENT_REMINDERS_ENABLED] = enabled }
    }

    override suspend fun setHabitRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HABIT_REMINDERS_ENABLED] = enabled }
    }

    override suspend fun setHomeModules(modules: List<String>) {
        dataStore.edit { it[Keys.HOME_MODULES] = modules.joinToString(separator = ",") }
    }

    override suspend fun setToolsOrder(order: List<String>) {
        dataStore.edit { it[Keys.TOOLS_ORDER] = order.joinToString(separator = ",") }
    }

    override suspend fun resetLayout() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.TAB_ORDER)
            prefs.remove(Keys.HOME_MODULES)
            prefs.remove(Keys.TOOLS_ORDER)
        }
    }

    private fun String?.toThemeMode(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == this } ?: AppSettings().themeMode

    private fun String?.toDayOfWeek(): DayOfWeek =
        DayOfWeek.entries.firstOrNull { it.name == this } ?: AppSettings().startOfWeek

    private fun String?.toNameList(): List<String> =
        this?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_KEY = stringPreferencesKey("accent_key")
        val START_OF_WEEK = stringPreferencesKey("start_of_week")
        val DEFAULT_HOME_VIEW = stringPreferencesKey("default_home_view")
        val DEFAULT_CALENDAR_VIEW = stringPreferencesKey("default_calendar_view")
        val TAB_ORDER = stringPreferencesKey("tab_order")
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val BREAK_MINUTES = intPreferencesKey("break_minutes")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val TASK_REMINDERS_ENABLED = booleanPreferencesKey("task_reminders_enabled")
        val EVENT_REMINDERS_ENABLED = booleanPreferencesKey("event_reminders_enabled")
        val HABIT_REMINDERS_ENABLED = booleanPreferencesKey("habit_reminders_enabled")
        val HOME_MODULES = stringPreferencesKey("home_modules")
        val TOOLS_ORDER = stringPreferencesKey("tools_order")
    }
}