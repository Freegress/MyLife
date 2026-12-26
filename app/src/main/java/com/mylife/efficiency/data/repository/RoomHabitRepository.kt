package com.mylife.efficiency.data.repository

import com.mylife.efficiency.data.local.dao.HabitDao
import com.mylife.efficiency.data.local.toDomain
import com.mylife.efficiency.data.local.toEntity
import com.mylife.efficiency.domain.model.Habit
import com.mylife.efficiency.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RoomHabitRepository(private val dao: HabitDao) : HabitRepository {
    override fun observeActive(): Flow<List<Habit>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeAll(): Flow<List<Habit>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun get(id: Long): Habit? = dao.findById(id)?.toDomain()

    override suspend fun count(): Int = dao.count()

    override suspend fun create(habit: Habit): Long = dao.insert(habit.toEntity())

    override suspend fun update(habit: Habit) = dao.update(habit.toEntity())

    override suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived)

    override suspend fun delete(id: Long) = dao.deleteById(id)
}
