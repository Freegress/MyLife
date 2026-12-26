package com.mylife.efficiency.data.local

import com.mylife.efficiency.data.local.entity.CategoryEntity
import com.mylife.efficiency.data.local.entity.FocusSessionEntity
import com.mylife.efficiency.data.local.entity.GoalEntity
import com.mylife.efficiency.data.local.entity.GoalHabitLinkEntity
import com.mylife.efficiency.data.local.entity.GoalTaskLinkEntity
import com.mylife.efficiency.data.local.entity.HabitEntity
import com.mylife.efficiency.data.local.entity.HabitRecordEntity
import com.mylife.efficiency.data.local.entity.IntervalReminderEntity
import com.mylife.efficiency.data.local.entity.ReminderEntity
import com.mylife.efficiency.data.local.entity.ScheduleEntryEntity
import com.mylife.efficiency.data.local.entity.TaskEntity
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.Goal
import com.mylife.efficiency.domain.model.GoalHabitLink
import com.mylife.efficiency.domain.model.GoalTaskLink
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.model.HabitRecord
import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.model.Reminder
import com.mylife.efficiency.domain.model.Repeat
import com.mylife.efficiency.domain.model.ScheduleEntry
import com.mylife.efficiency.domain.model.Task
import java.time.Instant
import java.time.LocalDate

/*
 * 实体 <-> 领域模型 的映射层。
 * 这里是唯一允许同时出现 Room 类型和领域类型的地方：
 * DAO 只吐 Entity，Repository 负责转换，domain/ 与 ui/ 永远看不到 Entity。
 */

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    iconKey = iconKey,
    colorArgb = colorArgb,
    sortOrder = sortOrder,
    type = type,
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    iconKey = iconKey,
    colorArgb = colorArgb,
    sortOrder = sortOrder,
    type = type,
    createdAt = createdAt.toEpochMilli(),
)

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    title = title,
    description = description,
    status = status,
    priority = priority,
    categoryId = categoryId,
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
    updatedAt = java.time.Instant.ofEpochMilli(updatedAt),
    dueAt = dueAt?.let(java.time.Instant::ofEpochMilli),
    plannedStartAt = plannedStartAt?.let(java.time.Instant::ofEpochMilli),
    plannedEndAt = plannedEndAt?.let(java.time.Instant::ofEpochMilli),
    estimatedMinutes = estimatedMinutes,
    actualSeconds = actualSeconds,
    completedAt = completedAt?.let(java.time.Instant::ofEpochMilli),
    repeat = Repeat(repeatKind, repeatDaysMask),
    reminderAt = reminderAt?.let(java.time.Instant::ofEpochMilli),
    iconKey = iconKey,
    colorArgb = colorArgb,
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    status = status,
    priority = priority,
    categoryId = categoryId,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
    dueAt = dueAt?.toEpochMilli(),
    plannedStartAt = plannedStartAt?.toEpochMilli(),
    plannedEndAt = plannedEndAt?.toEpochMilli(),
    estimatedMinutes = estimatedMinutes,
    actualSeconds = actualSeconds,
    completedAt = completedAt?.toEpochMilli(),
    repeatKind = repeat.kind,
    repeatDaysMask = repeat.daysMask,
    reminderAt = reminderAt?.toEpochMilli(),
    iconKey = iconKey,
    colorArgb = colorArgb,
)

fun HabitEntity.toDomain(): Habit = Habit(
    id = id,
    name = name,
    description = description,
    recordType = recordType,
    targetValue = targetValue,
    unit = unit,
    categoryId = categoryId,
    iconKey = iconKey,
    colorArgb = colorArgb,
    repeat = Repeat(repeatKind, repeatDaysMask),
    sortOrder = sortOrder,
    archived = archived,
    reminderMinutesOfDay = reminderMinutesOfDay,
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
)

fun Habit.toEntity(): HabitEntity = HabitEntity(
    id = id,
    name = name,
    description = description,
    recordType = recordType,
    targetValue = targetValue,
    unit = unit,
    categoryId = categoryId,
    iconKey = iconKey,
    colorArgb = colorArgb,
    repeatKind = repeat.kind,
    repeatDaysMask = repeat.daysMask,
    sortOrder = sortOrder,
    archived = archived,
    reminderMinutesOfDay = reminderMinutesOfDay,
    createdAt = createdAt.toEpochMilli(),
)

fun HabitRecordEntity.toDomain(): HabitRecord = HabitRecord(
    id = id,
    habitId = habitId,
    date = LocalDate.ofEpochDay(date),
    value = value,
    status = status,
    note = note,
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
    updatedAt = java.time.Instant.ofEpochMilli(updatedAt),
)

fun HabitRecord.toEntity(): HabitRecordEntity = HabitRecordEntity(
    id = id,
    habitId = habitId,
    date = date.toEpochDay(),
    value = value,
    status = status,
    note = note,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)

fun ScheduleEntryEntity.toDomain(): ScheduleEntry = ScheduleEntry(
    id = id,
    title = title,
    description = description,
    startAt = java.time.Instant.ofEpochMilli(startAt),
    endAt = java.time.Instant.ofEpochMilli(endAt),
    allDay = allDay,
    location = location,
    colorArgb = colorArgb,
    repeat = Repeat(repeatKind, repeatDaysMask),
    taskId = taskId,
    categoryId = categoryId,
    reminderAt = reminderAt?.let(java.time.Instant::ofEpochMilli),
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
)

fun ScheduleEntry.toEntity(): ScheduleEntryEntity = ScheduleEntryEntity(
    id = id,
    title = title,
    description = description,
    startAt = startAt.toEpochMilli(),
    endAt = endAt.toEpochMilli(),
    allDay = allDay,
    location = location,
    colorArgb = colorArgb,
    repeatKind = repeat.kind,
    repeatDaysMask = repeat.daysMask,
    taskId = taskId,
    categoryId = categoryId,
    reminderAt = reminderAt?.toEpochMilli(),
    createdAt = createdAt.toEpochMilli(),
)

fun GoalEntity.toDomain(): Goal = Goal(
    id = id,
    name = name,
    description = description,
    source = source,
    targetValue = targetValue,
    manualValue = manualValue,
    unit = unit,
    period = period,
    startDate = LocalDate.ofEpochDay(startDate),
    endDate = endDate?.let(LocalDate::ofEpochDay),
    status = status,
    categoryId = categoryId,
    createdAt = java.time.Instant.ofEpochMilli(createdAt),
)

fun Goal.toEntity(): GoalEntity = GoalEntity(
    id = id,
    name = name,
    description = description,
    source = source,
    targetValue = targetValue,
    manualValue = manualValue,
    unit = unit,
    period = period,
    startDate = startDate.toEpochDay(),
    endDate = endDate?.toEpochDay(),
    status = status,
    categoryId = categoryId,
    createdAt = createdAt.toEpochMilli(),
)

fun GoalTaskLinkEntity.toDomain(): GoalTaskLink = GoalTaskLink(goalId, taskId)

fun GoalHabitLinkEntity.toDomain(): GoalHabitLink = GoalHabitLink(goalId, habitId)

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    kind = kind,
    targetId = targetId,
    triggerAt = java.time.Instant.ofEpochMilli(triggerAt),
    title = title,
    body = body,
    enabled = enabled,
    repeatsDaily = repeatsDaily,
    minutesOfDay = minutesOfDay,
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    kind = kind,
    targetId = targetId,
    triggerAt = triggerAt.toEpochMilli(),
    title = title,
    body = body,
    enabled = enabled,
    repeatsDaily = repeatsDaily,
    minutesOfDay = minutesOfDay,
)

fun FocusSessionEntity.toDomain(): FocusSession = FocusSession(
    id = id,
    taskId = taskId,
    startedAt = java.time.Instant.ofEpochMilli(startedAt),
    endedAt = endedAt?.let(java.time.Instant::ofEpochMilli),
    plannedSeconds = plannedSeconds,
    status = status,
    note = note,
    elapsedSeconds = elapsedSeconds,
    segmentStartedAt = segmentStartedAt?.let(java.time.Instant::ofEpochMilli),
)

fun FocusSession.toEntity(): FocusSessionEntity = FocusSessionEntity(
    id = id,
    taskId = taskId,
    startedAt = startedAt.toEpochMilli(),
    endedAt = endedAt?.toEpochMilli(),
    plannedSeconds = plannedSeconds,
    status = status,
    note = note,
    elapsedSeconds = elapsedSeconds,
    segmentStartedAt = segmentStartedAt?.toEpochMilli(),
)

fun IntervalReminderEntity.toDomain(): IntervalReminder = IntervalReminder(
    id = id,
    title = title,
    note = note,
    intervalMinutes = intervalMinutes,
    anchorAt = Instant.ofEpochMilli(anchorAt),
    enabled = enabled,
    createdAt = Instant.ofEpochMilli(createdAt),
)

fun IntervalReminder.toEntity(): IntervalReminderEntity = IntervalReminderEntity(
    id = id,
    title = title,
    note = note,
    intervalMinutes = intervalMinutes,
    anchorAt = anchorAt.toEpochMilli(),
    enabled = enabled,
    createdAt = createdAt.toEpochMilli(),
)
