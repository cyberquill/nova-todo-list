package com.nova.core.database.repository

import com.nova.core.database.dao.ReminderDao
import com.nova.core.database.mapper.toDomain
import com.nova.core.database.mapper.toEntity
import com.nova.core.model.Reminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface ReminderRepository {
    fun observeForTask(taskId: Long): Flow<List<Reminder>>
    suspend fun getById(reminderId: Long): Reminder?
    suspend fun getAllEnabled(): List<Reminder>
    suspend fun upsert(reminder: Reminder): Long
    suspend fun delete(reminderId: Long)
}

@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val dao: ReminderDao,
) : ReminderRepository {
    override fun observeForTask(taskId: Long): Flow<List<Reminder>> =
        dao.observeForTask(taskId).map { entities -> entities.map { it.toDomain() } }

    override suspend fun getById(reminderId: Long): Reminder? = dao.getById(reminderId)?.toDomain()

    override suspend fun getAllEnabled(): List<Reminder> = dao.getAllEnabled().map { it.toDomain() }

    override suspend fun upsert(reminder: Reminder): Long = dao.upsert(reminder.toEntity())

    override suspend fun delete(reminderId: Long) = dao.deleteById(reminderId)
}
