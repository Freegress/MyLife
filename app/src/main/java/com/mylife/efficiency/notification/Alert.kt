package com.mylife.efficiency.notification

import com.mylife.efficiency.domain.model.*
import com.mylife.efficiency.domain.reminder.*
import com.mylife.efficiency.ui.screens.habits.isAchieved
import com.mylife.efficiency.ui.screens.habits.isScheduledOn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 保留发生日，避免跨午夜点击把次日任务提前完成。 */
internal data class AlertRef(val kind: ReminderKind, val key: String, val day: LocalDate) {
    val token get() = "${kind.name}/$key/${day.toEpochDay()}"
    val id get() = key.toLongOrNull() ?: -1L

    companion object {
        fun parse(value: String?): AlertRef? = runCatching {
            val (type, key, date) = requireNotNull(value).split('/')
            AlertRef(ReminderKind.valueOf(type), key, LocalDate.ofEpochDay(date.toLong()))
        }.getOrNull()
    }
}

internal data class Alert(
    val ref: AlertRef,
    val at: Instant,
    val title: String,
    val plan: PlannedReminder? = null,
)

internal data class AgendaData(
    val settings: AppSettings,
    val tasks: List<Task>,
    val events: List<ScheduleEntry>,
    val habits: List<Habit>,
    val records: List<HabitRecord>,
    val intervals: List<IntervalReminder>,
    val dates: List<Anniversary>,
    val zone: ZoneId,
) {
    fun task(ref: AlertRef) = tasks.firstOrNull { it.id == ref.id }?.onDate(ref.day, zone)
    fun habit(ref: AlertRef) = habits.firstOrNull { it.id == ref.id && !it.archived && it.isScheduledOn(ref.day, zone) }
    fun record(ref: AlertRef) = records.firstOrNull { it.date == ref.day && it.habitId == ref.id }

    fun valid(ref: AlertRef): Boolean = settings.remindersEnabled && when (ref.kind) {
        ReminderKind.TASK -> settings.taskRemindersEnabled && task(ref)?.let { !it.isCompleted && it.reminderAt != null } == true
        ReminderKind.EVENT -> settings.eventRemindersEnabled && events.any { it.id == ref.id && it.reminderAt != null }
        ReminderKind.HABIT -> settings.habitRemindersEnabled && habit(ref)?.let {
            it.reminderMinutesOfDay != null && !it.isAchieved(record(ref)) && record(ref)?.status != HabitStatus.SKIPPED
        } == true
        ReminderKind.INTERVAL -> intervals.any { it.id == ref.id && it.enabled }
        ReminderKind.ANNIVERSARY -> dates.any { it.id == ref.key && it.reminderDaysBefore != null && it.date == ref.day }
    }

    fun title(ref: AlertRef): String? = when (ref.kind) {
        ReminderKind.TASK -> task(ref)?.title
        ReminderKind.EVENT -> events.firstOrNull { it.id == ref.id }?.title
        ReminderKind.HABIT -> habit(ref)?.name
        ReminderKind.INTERVAL -> intervals.firstOrNull { it.id == ref.id }?.title
        ReminderKind.ANNIVERSARY -> dates.firstOrNull { it.id == ref.key }?.title
    }

    fun upcoming(now: Instant): List<Alert> {
        if (!settings.remindersEnabled) return emptyList()
        val day = now.atZone(zone).toLocalDate()
        val byId = habits.associateBy { it.id }
        val finished = records.filter { it.date == day &&
            (it.status == HabitStatus.SKIPPED || byId[it.habitId]?.isAchieved(it) == true)
        }.mapTo(mutableSetOf()) { it.habitId }
        val regular = planReminders(tasks, events, habits, settings, now, zone, finished).map {
            Alert(AlertRef(it.kind, it.targetId.toString(), it.occurrenceDay ?: it.triggerAt.atZone(zone).toLocalDate()),
                it.triggerAt, it.title, it)
        }
        val recurring = intervals.filter { it.enabled }.map {
            val at = IntervalRules.nextTrigger(it.anchorAt, it.intervalMinutes, now)
            Alert(AlertRef(ReminderKind.INTERVAL, it.id.toString(), at.atZone(zone).toLocalDate()), at, it.title)
        }
        val milestones = dates.mapNotNull {
            val lead = it.reminderDaysBefore ?: return@mapNotNull null
            val at = Reminder.at(it.date.minusDays(lead.toLong()), it.reminderMinutes, zone)
            if (at <= now) null else Alert(AlertRef(ReminderKind.ANNIVERSARY, it.id, it.date), at, it.title)
        }
        return (regular + recurring + milestones).sortedBy { it.at }
    }
}

/** “完成”是幂等操作，只有计数习惯允许连续加一。 */
internal fun Habit.quickRecord(day: LocalDate, old: HabitRecord?, now: Instant, skip: Boolean): HabitRecord? {
    if (archived || isAchieved(old) || old?.status == HabitStatus.SKIPPED) return null
    val amount = when {
        skip -> old?.value ?: 0.0
        recordType == HabitRecordType.COUNT -> (old?.value ?: 0.0) + 1
        recordType == HabitRecordType.CHECK -> 1.0
        else -> return null
    }
    val status = when {
        skip -> HabitStatus.SKIPPED
        recordType == HabitRecordType.CHECK || amount >= targetValue -> HabitStatus.DONE
        else -> HabitStatus.MISSED
    }
    return HabitRecord(id = old?.id ?: 0L, habitId = id, date = day, value = amount, status = status,
        note = old?.note.orEmpty(), createdAt = old?.createdAt ?: now, updatedAt = now)
}
