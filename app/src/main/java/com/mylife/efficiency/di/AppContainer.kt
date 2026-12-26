package com.mylife.efficiency.di

import android.content.Context
import com.mylife.efficiency.data.settings.AnniversaryStore
import com.mylife.efficiency.data.settings.anniversaryDataStore
import com.mylife.efficiency.data.local.AppDatabase
import com.mylife.efficiency.data.repository.RoomCategoryRepository
import com.mylife.efficiency.data.repository.RoomFocusRepository
import com.mylife.efficiency.data.repository.RoomGoalRepository
import com.mylife.efficiency.data.repository.RoomHabitRecordRepository
import com.mylife.efficiency.data.repository.RoomHabitRepository
import com.mylife.efficiency.data.repository.RoomIntervalReminderRepository
import com.mylife.efficiency.data.repository.RoomReminderRepository
import com.mylife.efficiency.data.repository.RoomScheduleRepository
import com.mylife.efficiency.data.repository.RoomTaskRepository
import com.mylife.efficiency.data.settings.DataStoreSettingsRepository
import com.mylife.efficiency.data.settings.settingsDataStore
import com.mylife.efficiency.domain.repository.CategoryRepository
import com.mylife.efficiency.domain.repository.FocusRepository
import com.mylife.efficiency.domain.repository.GoalRepository
import com.mylife.efficiency.domain.repository.HabitRecordRepository
import com.mylife.efficiency.domain.repository.HabitRepository
import com.mylife.efficiency.domain.repository.IntervalReminderRepository
import com.mylife.efficiency.domain.repository.ReminderRepository
import com.mylife.efficiency.domain.repository.ScheduleRepository
import com.mylife.efficiency.domain.repository.TaskRepository
import com.mylife.efficiency.domain.settings.SettingsRepository
import com.mylife.efficiency.domain.settings.ThemeController
import com.mylife.efficiency.notification.AlarmScheduler
import com.mylife.efficiency.notification.IntervalAlarmScheduler
import com.mylife.efficiency.notification.IntervalSync
import com.mylife.efficiency.notification.ReminderNotifications
import com.mylife.efficiency.notification.ReminderSync
import com.mylife.efficiency.ui.screens.calendar.CalendarFocus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock

/**
 * 手写依赖容器，替代 Hilt（见 ADR-005）。
 *
 * 生命周期跟随 Application，整个进程只有一个实例。
 * 这里只做装配，不含业务逻辑；所有依赖都是单例，由它统一持有。
 *
 * 测试注意：容器本身依赖真实的 Context，所以单测不使用容器，
 * 而是直接构造 Repository + 内存数据库（见 androidTest），
 * 或用假 Repository 直接构造 ViewModel（见 test）。
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    /** 应用级协程作用域：不随 Activity 销毁而取消。 */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 时间来源。注入而不是到处调 LocalDate.now()，单测才能固定"今天"。 */
    val clock: Clock = Clock.systemDefaultZone()

    /**
     * 数据库。默认分类在 [AppDatabase.create] 的 `onCreate` 回调里随建库写入一次，
     * 不在这里用协程检查"表是否为空"——那会让用户删掉的默认分类在下次冷启动时复活。
     */
    private val database: AppDatabase = AppDatabase.create(appContext, clock = clock)

    val settingsRepository: SettingsRepository =
        DataStoreSettingsRepository(appContext.settingsDataStore)

    val anniversaries = AnniversaryStore(appContext.anniversaryDataStore)
    val categoryRepository: CategoryRepository = RoomCategoryRepository(database.categoryDao())
    val taskRepository: TaskRepository = RoomTaskRepository(database.taskDao())
    val habitRepository: HabitRepository = RoomHabitRepository(database.habitDao())
    val habitRecordRepository: HabitRecordRepository = RoomHabitRecordRepository(database.habitRecordDao())
    val scheduleRepository: ScheduleRepository = RoomScheduleRepository(database.scheduleDao())
    val goalRepository: GoalRepository = RoomGoalRepository(database.goalDao())
    val focusRepository: FocusRepository = RoomFocusRepository(database.focusDao())
    val reminderRepository: ReminderRepository = RoomReminderRepository(database.reminderDao())
    val intervalReminderRepository: IntervalReminderRepository =
        RoomIntervalReminderRepository(database.intervalReminderDao())

    val themeController: ThemeController = ThemeController(settingsRepository, applicationScope)

    /** 任务 -> 日历 的一次性跳转请求（见 CalendarFocus 的注释）。 */
    val calendarFocus: CalendarFocus = CalendarFocus()

    private val alarmScheduler: AlarmScheduler = AlarmScheduler(appContext)
    private val intervalAlarmScheduler: IntervalAlarmScheduler = IntervalAlarmScheduler(appContext)

    /**
     * 提醒协调器：跟随数据变化重算提醒台账并排闹钟。
     *
     * 构造完立刻 start()：进程起来一次就把台账对齐一次，
     * 这也是"关机期间错过 / 改过时间 / 删过任务"的兜底路径。
     */
    val reminderSync: ReminderSync = ReminderSync(
        clock = clock,
        settingsRepository = settingsRepository,
        taskRepository = taskRepository,
        scheduleRepository = scheduleRepository,
        habitRepository = habitRepository,
        reminderRepository = reminderRepository,
        scheduler = alarmScheduler,
        scope = applicationScope,
    )

    /** 定时提醒（每隔一段时间提醒一次）的闹钟协调器，与 ReminderSync 同构、各自一条链。 */
    val intervalSync: IntervalSync = IntervalSync(
        clock = clock,
        settingsRepository = settingsRepository,
        intervalRepository = intervalReminderRepository,
        scheduler = intervalAlarmScheduler,
        scope = applicationScope,
    )

    init {
        ReminderNotifications.ensureChannel(appContext)
        reminderSync.start()
        intervalSync.start()
    }

    /** 数据库句柄仅用于测试与备份（阶段 8），业务代码不得直接用。 */
    internal fun database(): AppDatabase = database
}
