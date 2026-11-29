package com.netpulse.app.service

import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.netpulse.app.data.UserPreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts [SpeedMonitorService] after device boot or package replacement if
 * the user had monitoring enabled.
 *
 * Uses [goAsync] so DataStore I/O runs off the main thread without risking an ANR.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val shouldStart = userPreferencesRepository.isMonitoringEnabled.first()
                if (shouldStart) {
                    tryStartForegroundService(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun tryStartForegroundService(context: Context) {
        val serviceIntent = Intent(context, SpeedMonitorService::class.java)
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            ) {
                // System blocked background FGS launch; keep preference intact or
                // let the user resume when opening the app. UsageSyncWorker remains scheduled.
                return
            }
        }
    }
}
