package com.nova.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.nova.core.database.entities.TaskEntity
import com.nova.core.database.entities.TaskTagCrossRef
import com.nova.core.database.entities.TaskWithRelations
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("UPDATE tasks SET listId = :inboxListId WHERE listId = :listId")
    suspend fun moveTasksToInbox(listId: Long, inboxListId: Long)

    @Query("UPDATE tasks SET isCompleted = :isCompleted, completedAt = :completedAt, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun setCompleted(taskId: Long, isCompleted: Boolean, completedAt: Long?, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRefs(refs: List<TaskTagCrossRef>)

    @Query("DELETE FROM task_tag_cross_ref WHERE taskId = :taskId")
    suspend fun clearCrossRefsForTask(taskId: Long)

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeTaskWithRelations(taskId: Long): Flow<TaskWithRelations?>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getTaskWithRelations(taskId: Long): TaskWithRelations?

    /** Whole-database read used by the JSON export in Settings > Data (§8.2). */
    @Transaction
    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun getAllWithRelations(): List<TaskWithRelations>

    @Query("UPDATE tasks SET dueAt = :dueAt, dueHasTime = :dueHasTime, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun setDue(taskId: Long, dueAt: Long?, dueHasTime: Boolean, updatedAt: Long)

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteCompleted()

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()

    /**
     * The [com.nova.core.model.TaskFilter] SQL is built dynamically in the repository layer
     * (column names only — values are always bound as query args, never concatenated).
     */
    @Transaction
    @RawQuery(observedEntities = [TaskEntity::class, TaskTagCrossRef::class])
    fun observeFiltered(query: SupportSQLiteQuery): Flow<List<TaskWithRelations>>

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("SELECT listId, COUNT(*) AS total, SUM(CASE WHEN isCompleted = 0 THEN 1 ELSE 0 END) AS open FROM tasks GROUP BY listId")
    fun observeListCounts(): Flow<List<ListTaskCounts>>
}

data class ListTaskCounts(val listId: Long, val total: Int, val open: Int)
