package com.netpulse.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.netpulse.app.service.UsageSyncWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry-point.
 *
 * - `@HiltAndroidApp` triggers Hilt's code generation and sets up the
 *   application-level dependency container.
 * - Implements [Configuration.Provider] so WorkManager uses [HiltWorkerFactory]
 *   to construct `@HiltWorker` classes such as [UsageSyncWorker].
 */
@HiltAndroidApp
class NetPulseApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        UsageSyncWorker.schedule(this)
    }
}
