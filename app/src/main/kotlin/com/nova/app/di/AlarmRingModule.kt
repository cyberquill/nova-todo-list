package com.nova.app.di

import android.content.Context
import android.content.Intent
import com.nova.app.AlarmRingActivity
import com.nova.core.reminders.AlarmRingIntentProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AlarmRingModule {
    @Provides
    fun provideAlarmRingIntentProvider(@ApplicationContext context: Context): AlarmRingIntentProvider =
        object : AlarmRingIntentProvider {
            override fun createIntent(reminderId: Long, taskId: Long): Intent =
                Intent(context, AlarmRingActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(AlarmRingActivity.EXTRA_REMINDER_ID, reminderId)
                    .putExtra(AlarmRingActivity.EXTRA_TASK_ID, taskId)
        }
}
