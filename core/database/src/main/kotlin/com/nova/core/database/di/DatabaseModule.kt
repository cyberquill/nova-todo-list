package com.nova.core.database.di

import android.content.Context
import androidx.room.Room
import com.nova.core.database.NovaDatabase
import com.nova.core.database.dao.ReminderDao
import com.nova.core.database.dao.TagDao
import com.nova.core.database.dao.TaskDao
import com.nova.core.database.dao.TaskListDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideNovaDatabase(@ApplicationContext context: Context): NovaDatabase =
        Room.databaseBuilder(context, NovaDatabase::class.java, NovaDatabase.DATABASE_NAME)
            .addCallback(SeedDataCallback)
            .build()

    @Provides
    fun provideTaskListDao(db: NovaDatabase): TaskListDao = db.taskListDao()

    @Provides
    fun provideTaskDao(db: NovaDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideTagDao(db: NovaDatabase): TagDao = db.tagDao()

    @Provides
    fun provideReminderDao(db: NovaDatabase): ReminderDao = db.reminderDao()
}
