package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.IntervalReminderDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.repository.IntervalReminderRepository
import com.mylife.efficiency.domain.reminder.IntervalRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RoomIntervalReminderRepository(
    private val dao: IntervalReminderDao,
) : IntervalReminderRepository {

    override fun observeAll(): Flow<List<IntervalReminder>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun all(): List<IntervalReminder> = dao.all().map { it.toDomain() }

    override suspend fun findById(id: Long): IntervalReminder? = dao.findById(id)?.toDomain()

    /**
     * 写入前统一夹一次间隔区间：界面之外的调用（比如以后导入数据）也不会写出非法值，
     * 否则一个 0 或 -5 会让闹钟链在原地打转。
     */
    override suspend fun upsert(reminder: IntervalReminder): Long =
        dao.upsert(
            reminder
                .copy(intervalMinutes = IntervalRules.coerceIntervalMinutes(reminder.intervalMinutes))
                .toEntity(),
        )

    override suspend fun delete(id: Long) = dao.deleteById(id)
}