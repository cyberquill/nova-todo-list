package com.nova.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nova.core.reminders.NotificationChannels
import com.nova.core.reminders.RescheduleWorker
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.initialize
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class NovaApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        enqueuePeriodicSelfHeal()
        initializeAppCheck()
    }

    /**
     * §6.4 — "Enable Firebase App Check (Play Integrity) … Do not ship without it": App Check is
     * what makes calling the Gemini API straight from the client acceptable without running our
     * own key-holding proxy.
     *
     * The provider differs per variant and is supplied by `src/debug` and `src/release` — see
     * `AppCheckProvider.kt` in each. Keeping it in source sets rather than behind a
     * `BuildConfig.DEBUG` branch means the debug-only artifact never reaches the release
     * compile classpath.
     */
    private fun initializeAppCheck() {
        Firebase.initialize(this)
        Firebase.appCheck.installAppCheckProviderFactory(appCheckProviderFactory())
    }

    /** §5.4 — periodic ~6h self-heal for OEM alarm-killing, constraint-free. */
    private fun enqueuePeriodicSelfHeal() {
        val request = PeriodicWorkRequestBuilder<RescheduleWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            RescheduleWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
