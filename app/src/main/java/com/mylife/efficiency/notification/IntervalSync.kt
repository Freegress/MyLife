package com.mylife.efficiency.notification

import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.reminder.IntervalRules
import com.mylife.efficiency.domain.repository.IntervalReminderRepository
import com.mylife.efficiency.domain.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

/**
 * 让系统闹钟与"定时提醒"表保持一致。
 *
 * 幂等：每次都是"算全量 → 取消过期的 → 排下一次"，重复执行结果相同；
 * 与 ReminderSync 同构，但用自己的一张表、一条闹钟链。
 * 用户总开关（[com.mylife.efficiency.domain.model.AppSettings.remindersEnabled]）关掉时全部取消。
 */
class IntervalSync(
    private val clock: Clock,
    private val settingsRepository: SettingsRepository,
    private val intervalRepository: IntervalReminderRepository,
    private val scheduler: IntervalAlarmScheduler,
    private val scope: CoroutineScope,
) {

    /** 上一次排过闹钟的 id，用来取消被删除/关闭的那些。 */
    private var scheduledIds: Set<Long> = emptySet()

    fun start() {
        scope.launch {
            combine(
                settingsRepository.settings,
                intervalRepository.observeAll(),
            ) { settings, reminders -> settings.remindersEnabled to reminders }
                .collectLatest { (enabled, reminders) ->
                    withContext(Dispatchers.IO) { apply(enabled, reminders) }
                }
        }
    }

    /** 重启 / 时间变更后的补排。 */
    fun requestSync() {
        scope.launch {
            val settings = withContext(Dispatchers.IO) { settingsRepository.settings.first() }
            val reminders = withContext(Dispatchers.IO) { intervalRepository.observeAll().first() }
            withContext(Dispatchers.IO) { apply(settings.remindersEnabled, reminders) }
        }
    }

    internal fun apply(remindersEnabled: Boolean, reminders: List<IntervalReminder>) {
        val now = Instant.now(clock)
        val active = if (remindersEnabled) reminders.filter { it.enabled } else emptyList()

        // 1. 先取消所有已经不该有的闹钟（被删、被关、总开关关掉）。
        val activeIds = active.mapTo(mutableSetOf()) { it.id }
        (scheduledIds - activeIds).forEach { staleId ->
            reminders.firstOrNull { it.id == staleId }?.let { scheduler.cancel(it) }
        }

        // 2. 重新排：取消再排，避免"改了间隔但仍落在旧时刻"。
        active.forEach { reminder ->
            scheduler.cancel(reminder)
            scheduler.schedule(reminder, IntervalRules.nextTrigger(reminder.anchorAt, reminder.intervalMinutes, now))
        }
        scheduledIds = activeIds
    }
}