package com.mylife.efficiency.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mylife.efficiency.EfficiencyApplication
import com.mylife.efficiency.domain.model.Priority
import java.time.LocalDate
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.ui.screens.calendar.CalendarViewModel
import com.mylife.efficiency.ui.screens.calendar.EventEditorViewModel
import com.mylife.efficiency.ui.screens.categories.CategoryViewModel
import com.mylife.efficiency.ui.screens.focus.FocusViewModel
import com.mylife.efficiency.ui.screens.tools.PlannerViewModel
import com.mylife.efficiency.ui.screens.habits.HabitDetailViewModel
import com.mylife.efficiency.ui.screens.habits.HabitEditorViewModel
import com.mylife.efficiency.ui.screens.goals.GoalDetailViewModel
import com.mylife.efficiency.ui.screens.goals.GoalEditorViewModel
import com.mylife.efficiency.ui.screens.goals.GoalListViewModel
import com.mylife.efficiency.ui.screens.habits.HabitListViewModel
import com.mylife.efficiency.ui.screens.intervals.IntervalViewModel
import com.mylife.efficiency.ui.screens.home.HomeViewModel
import com.mylife.efficiency.ui.screens.more.MoreViewModel
import com.mylife.efficiency.ui.screens.stats.StatsViewModel
import com.mylife.efficiency.ui.screens.tasks.TaskEditorViewModel
import com.mylife.efficiency.ui.screens.tasks.TaskListViewModel

/** 从 CreationExtras 里取 Application，再取手写容器。不引入 DI 框架。 */
fun CreationExtras.appContainer(): AppContainer =
    (this[APPLICATION_KEY] as EfficiencyApplication).container

/**
 * 无参 ViewModel 的工厂。带参数的（任务编辑器要 taskId）用下面的函数现造，
 * 这样就不用引 SavedStateHandle 或 Hilt。
 */
object AppViewModelFactory {

    val factory = viewModelFactory {
        initializer { HomeViewModel(appContainer()) }
        initializer { TaskListViewModel(appContainer()) }
        initializer { CategoryViewModel(appContainer()) }
        initializer { HabitListViewModel(appContainer()) }
        initializer { CalendarViewModel(appContainer()) }
        initializer { PlannerViewModel(appContainer()) }
        initializer { FocusViewModel(appContainer()) }
        initializer { MoreViewModel(appContainer()) }
        initializer { GoalListViewModel(appContainer()) }
        initializer { StatsViewModel(appContainer()) }
        initializer { ToolsOrderViewModel(appContainer().settingsRepository) }
        initializer { IntervalViewModel(appContainer().intervalReminderRepository, appContainer().clock) }
    }

    fun taskEditor(taskId: Long, priority: Priority = Priority.MEDIUM, date: LocalDate? = null) = viewModelFactory {
        initializer { TaskEditorViewModel(appContainer(), taskId, priority, date) }
    }

    fun habitEditor(habitId: Long) = viewModelFactory {
        initializer { HabitEditorViewModel(appContainer(), habitId) }
    }

    fun eventEditor(eventId: Long, initialStartMillis: Long) = viewModelFactory {
        initializer { EventEditorViewModel(appContainer(), eventId, initialStartMillis) }
    }

    fun habitDetail(habitId: Long) = viewModelFactory {
        initializer { HabitDetailViewModel(appContainer(), habitId) }
    }
    fun goalEditor(goalId: Long) = viewModelFactory {
        initializer { GoalEditorViewModel(appContainer(), goalId) }
    }

    fun goalDetail(goalId: Long) = viewModelFactory {
        initializer { GoalDetailViewModel(appContainer(), goalId) }
    }
}
