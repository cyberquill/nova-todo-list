package com.nova.core.database.di

import com.nova.core.database.repository.ReminderRepository
import com.nova.core.database.repository.ReminderRepositoryImpl
import com.nova.core.database.repository.TagRepository
import com.nova.core.database.repository.TagRepositoryImpl
import com.nova.core.database.repository.TaskListRepository
import com.nova.core.database.repository.TaskListRepositoryImpl
import com.nova.core.database.repository.TaskRepository
import com.nova.core.database.repository.TaskRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindTaskListRepository(impl: TaskListRepositoryImpl): TaskListRepository

    @Binds
    abstract fun bindTaskRepository(impl: TaskRepositoryImpl): TaskRepository

    @Binds
    abstract fun bindTagRepository(impl: TagRepositoryImpl): TagRepository

    @Binds
    abstract fun bindReminderRepository(impl: ReminderRepositoryImpl): ReminderRepository
}
