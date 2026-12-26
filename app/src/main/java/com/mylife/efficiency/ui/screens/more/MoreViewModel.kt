package com.mylife.efficiency.ui.screens.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.ui.navigation.TabDestination
import com.mylife.efficiency.ui.screens.calendar.CalendarView
import com.mylife.efficiency.ui.screens.home.HomeModules
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 更多页里与偏好有关的读写。
 *
 * 阶段 7 之前这里只管"日历默认视图"，现在它是设置的总入口：专注/休息时长、
 * 提醒开关、首页模块、底部入口、强调色（强调色本身走 ThemeController，页面只转发）。
 *
 * 所有开关都是"立即写 DataStore"，没有"保存"按钮——设置项都是可逆的小事，
 * 多一步确认只会让人误以为没生效。
 */
class MoreViewModel(container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings(),
        )

    /** 存的是字符串 key，读出来时统一走 [CalendarView.fromKey] 兜底。 */
    val defaultCalendarView: StateFlow<CalendarView> = settingsRepository.settings
        .map { CalendarView.fromKey(it.defaultCalendarView) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarView.WEEK,
        )

    fun setDefaultCalendarView(view: CalendarView) {
        viewModelScope.launch { settingsRepository.setDefaultCalendarView(view.key) }
    }

    fun setFocusMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepository.setFocusMinutes(minutes) }
    }

    fun setBreakMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepository.setBreakMinutes(minutes) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindersEnabled(enabled) }
    }

    fun setTaskRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTaskRemindersEnabled(enabled) }
    }

    fun setEventRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEventRemindersEnabled(enabled) }
    }

    fun setHabitRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHabitRemindersEnabled(enabled) }
    }

    fun setHomeModule(key: String, enabled: Boolean) {
        val current = HomeModules.toggle(settings.value.homeModules, key, enabled)
        viewModelScope.launch { settingsRepository.setHomeModules(current) }
    }

    fun moveHomeModule(key: String, delta: Int) {
        val current = HomeModules.move(settings.value.homeModules, key, delta)
        viewModelScope.launch { settingsRepository.setHomeModules(current) }
    }

    fun setTabVisible(tab: TabDestination, visible: Boolean) {
        val current = TabDestination.withVisibility(settings.value.tabOrder, tab, visible)
        viewModelScope.launch { settingsRepository.setTabOrder(current) }
    }

    fun moveTab(tab: TabDestination, delta: Int) {
        val current = TabDestination.moved(settings.value.tabOrder, tab, delta)
        viewModelScope.launch { settingsRepository.setTabOrder(current) }
    }

    /** 恢复默认布局：只重置布局（底部入口顺序 + 首页模块），不碰主题、时长与提醒开关。 */
    fun resetLayout() {
        viewModelScope.launch { settingsRepository.resetLayout() }
    }
}