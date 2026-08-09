package com.nova.core.database.repository

import com.nova.core.database.dao.TaskDao
import com.nova.core.database.dao.TaskListDao
import com.nova.core.database.mapper.toDomain
import com.nova.core.database.mapper.toEntity
import com.nova.core.model.INBOX_LIST_ID
import com.nova.core.model.TaskList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface TaskListRepository {
    fun observeLists(): Flow<List<TaskList>>
    suspend fun getAll(): List<TaskList>
    suspend fun upsert(list: TaskList): Long

    /** Never deletes tasks — they are moved to Inbox first (§4.2). */
    suspend fun delete(listId: Long)
    suspend fun deleteAllExceptInbox()
}

@Singleton
class TaskListRepositoryImpl @Inject constructor(
    private val dao: TaskListDao,
    private val taskDao: TaskDao,
) : TaskListRepository {
    override fun observeLists(): Flow<List<TaskList>> = dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAll(): List<TaskList> = dao.getAll().map { it.toDomain() }

    override suspend fun upsert(list: TaskList): Long = dao.upsert(list.toEntity())

    override suspend fun delete(listId: Long) {
        require(listId != INBOX_LIST_ID) { "The Inbox list cannot be deleted" }
        // Order matters: rehome the tasks *before* the list row disappears (§4.2).
        taskDao.moveTasksToInbox(listId, INBOX_LIST_ID)
        dao.deleteById(listId)
    }

    override suspend fun deleteAllExceptInbox() {
        taskDao.deleteAll()
        dao.deleteAllExceptInbox(INBOX_LIST_ID)
    }
}
