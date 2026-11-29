package com.netpulse.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.netpulse.app.data.AppSettings
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.UsageRepository
import com.netpulse.app.data.UserPreferencesRepository
import com.netpulse.app.domain.CounterDeltaTracker
import com.netpulse.app.domain.SpeedCalculator
import com.netpulse.app.domain.SpeedSample
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground service monitoring real-time network speed and persisting daily usage.
 *
 * Efficiency design:
 * - Event-driven network tracking via [ConnectivityManager.NetworkCallback] instead
 *   of polling network capabilities every second.
 * - Screen-aware polling via `ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF`: wakes at
 *   1s/2s while interactive, backs off to 15s usage-only checkpoints while screen is off,
 *   and wakes immediately when the screen turns on.
 * - Deduplicates notification updates via [SpeedNotificationBuilder.buildIfChanged] so
 *   idle periods (`0 B/s`) incur zero `NotificationManager.notify` Binder IPC.
 * - Uses monotonic [SystemClock.elapsedRealtime] so clock/NTP jumps cannot skew speed.
 */
@AndroidEntryPoint
class SpeedMonitorService : Service() {

    companion object {
        const val ACTION_STOP = "com.netpulse.app.action.STOP"
        private const val USAGE_WRITE_INTERVAL_MS = 15_000L
    }

    @Inject lateinit var speedRepository:           SpeedRepository
    @Inject lateinit var usageRepository:           UsageRepository
    @Inject lateinit var notificationBuilder:       SpeedNotificationBuilder
    @Inject lateinit var settingsRepository:        SettingsRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository

    private val serviceJob   = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private val wakeSignal   = Channel<Unit>(Channel.CONFLATED)

    private var prevRxBytes      = 0L
    private var prevTxBytes      = 0L
    private var prevElapsedMs    = 0L

    private val usageTracker     = CounterDeltaTracker()
    private var lastUsageWriteMs = 0L

    @Volatile
    private var currentSettings     = AppSettings()
    @Volatile
    private var isWifiConnected     = false
    @Volatile
    private var isScreenInteractive = true

    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val connectivityManager: ConnectivityManager by lazy {
        getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    private val powerManager: PowerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            isWifiConnected = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }

        override fun onLost(network: Network) {
            isWifiConnected = queryIsWifiActive()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    wakeSignal.trySend(Unit)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isWifiConnected = queryIsWifiActive()
        isScreenInteractive = powerManager.isInteractive
        notificationBuilder.resetCache()
        speedRepository.updateMonitoring(true)

        startForegroundCompat(
            notificationBuilder.build(SpeedSample.ZERO, isWifiConnected, currentSettings),
        )
        registerCallbacks()
        observeSettings()
        startMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                try {
                    userPreferencesRepository.setMonitoringEnabled(false)
                } finally {
                    stopSelf()
                }
            }
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        unregisterCallbacks()
        wakeSignal.close()
        serviceJob.cancel()
        speedRepository.updateMonitoring(false)
        speedRepository.updateSpeed(SpeedSample.ZERO)
    }

    private fun registerCallbacks() {
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    private fun unregisterCallbacks() {
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        runCatching { unregisterReceiver(screenReceiver) }
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForegroundSpecialUse(notification)
        } else {
            startForeground(SpeedNotificationBuilder.NOTIFICATION_ID, notification)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun startForegroundSpecialUse(notification: android.app.Notification) {
        startForeground(
            SpeedNotificationBuilder.NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun observeSettings() {
        serviceScope.launch {
            settingsRepository.settings.collect { settings ->
                currentSettings = settings
                wakeSignal.trySend(Unit)
            }
        }
    }

    private fun startMonitoring() {
        serviceScope.launch {
            while (isActive) {
                try {
                    sampleOnce()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }

                val sleepMs = if (isScreenInteractive) {
                    currentSettings.updateInterval.millis
                } else {
                    USAGE_WRITE_INTERVAL_MS
                }
                withTimeoutOrNull(sleepMs) {
                    wakeSignal.receive()
                }
            }
        }
    }

    private suspend fun sampleOnce() {
        val now     = SystemClock.elapsedRealtime()
        val rxBytes = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val txBytes = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val elapsed = if (prevElapsedMs == 0L) 0L else now - prevElapsedMs

        val sample = SpeedCalculator.calculate(
            previousRxBytes = prevRxBytes,
            previousTxBytes = prevTxBytes,
            currentRxBytes  = rxBytes,
            currentTxBytes  = txBytes,
            elapsedMillis   = elapsed,
        )

        prevRxBytes   = rxBytes
        prevTxBytes   = txBytes
        prevElapsedMs = now

        val wifi = isWifiConnected

        if (isScreenInteractive) {
            speedRepository.updateSpeed(sample)
            notificationBuilder.buildIfChanged(sample, wifi, currentSettings)?.let { notification ->
                notificationManager.notify(
                    SpeedNotificationBuilder.NOTIFICATION_ID,
                    notification,
                )
            }
        }

        if (lastUsageWriteMs == 0L) {
            usageTracker.update(rxBytes, txBytes)
            lastUsageWriteMs = now
        } else if (now - lastUsageWriteMs >= USAGE_WRITE_INTERVAL_MS) {
            lastUsageWriteMs = now
            val delta = usageTracker.update(rxBytes, txBytes)
            if (delta.rxBytes > 0L || delta.txBytes > 0L) {
                writeUsage(rxDelta = delta.rxBytes, txDelta = delta.txBytes, isWifi = wifi)
            }
        }
    }

    private suspend fun writeUsage(rxDelta: Long, txDelta: Long, isWifi: Boolean) {
        usageRepository.addBytes(
            date          = LocalDate.now(),
            mobileRxDelta = if (isWifi) 0L else rxDelta,
            mobileTxDelta = if (isWifi) 0L else txDelta,
            wifiRxDelta   = if (isWifi) rxDelta else 0L,
            wifiTxDelta   = if (isWifi) txDelta else 0L,
        )
    }

    private fun queryIsWifiActive(): Boolean {
        val caps = connectivityManager.getNetworkCapabilities(
            connectivityManager.activeNetwork ?: return false,
        ) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
