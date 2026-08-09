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
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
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
     * Play Integrity cannot attest an emulator or a debug-signed build, so debug builds install
     * the debug provider instead. On first run it prints a debug token to logcat under the tag
     * `DebugAppCheckProvider`; register that token in the Firebase console (App Check → Apps →
     * Manage debug tokens) or every AI call will fail with "This AI Logic Project is inactive".
     */
    private fun initializeAppCheck() {
        Firebase.initialize(this)
        Firebase.appCheck.installAppCheckProviderFactory(
            if (BuildConfig.DEBUG) {
                DebugAppCheckProviderFactory.getInstance()
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            },
        )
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
