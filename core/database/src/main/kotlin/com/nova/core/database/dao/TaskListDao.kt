package com.nova.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nova.core.database.entities.TaskListEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskListDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(list: TaskListEntity): Long

    @Query("DELETE FROM task_lists WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM task_lists WHERE isArchived = 0 ORDER BY sortOrder")
    fun observeAll(): Flow<List<TaskListEntity>>

    @Query("SELECT * FROM task_lists WHERE id = :id")
    suspend fun getById(id: Long): TaskListEntity?

    @Query("SELECT COUNT(*) FROM task_lists")
    suspend fun count(): Int

    @Query("SELECT * FROM task_lists ORDER BY sortOrder")
    suspend fun getAll(): List<TaskListEntity>

    @Query("DELETE FROM task_lists WHERE id != :inboxListId")
    suspend fun deleteAllExceptInbox(inboxListId: Long)
}
