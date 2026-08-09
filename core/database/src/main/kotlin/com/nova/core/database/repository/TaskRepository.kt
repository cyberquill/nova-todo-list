package com.nova.core.database.repository

import com.nova.core.database.TaskFilterQueryBuilder
import com.nova.core.database.dao.ListTaskCounts
import com.nova.core.database.dao.TagDao
import com.nova.core.database.dao.TaskDao
import com.nova.core.database.entities.TagEntity
import com.nova.core.database.mapper.crossRefsFor
import com.nova.core.database.mapper.toDomain
import com.nova.core.database.mapper.toEntity
import com.nova.core.model.Task
import com.nova.core.model.TaskFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface TaskRepository {
    fun observeTask(taskId: Long): Flow<Task?>
    fun observeFiltered(filter: TaskFilter): Flow<List<Task>>
    fun observeListCounts(): Flow<List<ListTaskCounts>>

    suspend fun getTask(taskId: Long): Task?
    suspend fun getAll(): List<Task>

    /** Upserts the task and replaces its tag associations (tag names are created on demand). */
    suspend fun save(task: Task, tagNames: List<String>): Long
    suspend fun setCompleted(taskId: Long, isCompleted: Boolean, completedAtEpochMillis: Long?)

    /** Used by calendar drag-to-reschedule (§10.2) — moves only the due date, nothing else. */
    suspend fun setDue(taskId: Long, dueAtEpochMillis: Long?, dueHasTime: Boolean)
    suspend fun delete(taskId: Long)
    suspend fun moveListTasksToInbox(listId: Long, inboxListId: Long)

    /** Settings > Data (§8.2). */
    suspend fun clearCompleted()
    suspend fun deleteAll()
}

@Singleton
class TaskRepositoryImpl @Inject constructor(
    private val taskDao: TaskDao,
    private val tagDao: TagDao,
) : TaskRepository {

    override fun observeTask(taskId: Long): Flow<Task?> = taskDao.observeTaskWithRelations(taskId).map { it?.toDomain() }

    override fun observeFiltered(filter: TaskFilter): Flow<List<Task>> {
        val query = TaskFilterQueryBuilder.build(filter)
        return taskDao.observeFiltered(query).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeListCounts(): Flow<List<ListTaskCounts>> = taskDao.observeListCounts()

    override suspend fun getTask(taskId: Long): Task? = taskDao.getTaskWithRelations(taskId)?.toDomain()

    override suspend fun getAll(): List<Task> = taskDao.getAllWithRelations().map { it.toDomain() }

    override suspend fun save(task: Task, tagNames: List<String>): Long {
        val taskId = taskDao.upsert(task.toEntity())
        val tagIds = tagNames.map { name ->
            tagDao.findByName(name)?.id ?: tagDao.insert(TagEntity(name = name, color = 0xFF9A9AAE.toInt()))
        }
        taskDao.clearCrossRefsForTask(taskId)
        if (tagIds.isNotEmpty()) {
            taskDao.insertCrossRefs(crossRefsFor(taskId, tagIds))
        }
        return taskId
    }

    override suspend fun setCompleted(taskId: Long, isCompleted: Boolean, completedAtEpochMillis: Long?) {
        taskDao.setCompleted(taskId, isCompleted, completedAtEpochMillis, updatedAt = System.currentTimeMillis())
    }

    override suspend fun setDue(taskId: Long, dueAtEpochMillis: Long?, dueHasTime: Boolean) {
        taskDao.setDue(taskId, dueAtEpochMillis, dueHasTime, updatedAt = System.currentTimeMillis())
    }

    override suspend fun delete(taskId: Long) = taskDao.deleteById(taskId)

    override suspend fun moveListTasksToInbox(listId: Long, inboxListId: Long) =
        taskDao.moveTasksToInbox(listId, inboxListId)

    override suspend fun clearCompleted() = taskDao.deleteCompleted()

    override suspend fun deleteAll() = taskDao.deleteAll()
}
