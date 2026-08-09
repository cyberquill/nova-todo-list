package com.nova.core.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * §5.1 / §5.4 — self-heal path. `rescheduleAll()` is idempotent, so both the periodic
 * ~6h job and the boot/timezone one-shot enqueue the same worker.
 */
@HiltWorker
class RescheduleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val reminderScheduler: ReminderScheduler,
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = try {
        reminderScheduler.rescheduleAll()
        Result.success()
    } catch (t: Throwable) {
        Result.retry()
    }

    companion object {
        const val PERIODIC_WORK_NAME = "reschedule_all_periodic"
    }
}
