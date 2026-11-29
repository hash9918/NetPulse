package com.netpulse.app.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.netpulse.app.data.NetworkUsageReader
import com.netpulse.app.data.UsageRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager safety net (every 15 minutes) that reconciles today's
 * Room row with [NetworkUsageReader] (`NetworkStatsManager`).
 *
 * - If Usage Access is missing (`getTodayUsage()` returns `null`), does nothing
 *   and returns [Result.success] so WorkManager does not enter retry backoff.
 * - Computes positive-only deltas (`max(0, networkStats - stored)`) and feeds
 *   them into [UsageRepository.addBytes], so stored totals are **only raised,
 *   never lowered** (preserving any fresher TrafficStats increments already
 *   recorded by [SpeedMonitorService]).
 */
@HiltWorker
class UsageSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val networkUsageReader: NetworkUsageReader,
    private val usageRepository: UsageRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val snapshot = networkUsageReader.getTodayUsage() ?: return Result.success()

        val today  = LocalDate.now()
        val stored = usageRepository.getDay(today)

        val mobileRxDelta = (snapshot.mobileRx - (stored?.mobileRx ?: 0L)).coerceAtLeast(0L)
        val mobileTxDelta = (snapshot.mobileTx - (stored?.mobileTx ?: 0L)).coerceAtLeast(0L)
        val wifiRxDelta   = (snapshot.wifiRx   - (stored?.wifiRx   ?: 0L)).coerceAtLeast(0L)
        val wifiTxDelta   = (snapshot.wifiTx   - (stored?.wifiTx   ?: 0L)).coerceAtLeast(0L)

        if (mobileRxDelta > 0L || mobileTxDelta > 0L || wifiRxDelta > 0L || wifiTxDelta > 0L) {
            usageRepository.addBytes(
                date          = today,
                mobileRxDelta = mobileRxDelta,
                mobileTxDelta = mobileTxDelta,
                wifiRxDelta   = wifiRxDelta,
                wifiTxDelta   = wifiTxDelta,
            )
        }

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "netpulse_usage_sync"

        /**
         * Enqueues the 15-minute periodic sync if not already scheduled.
         * Uses [ExistingPeriodicWorkPolicy.KEEP] so existing schedules are preserved.
         */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(
                15L,
                TimeUnit.MINUTES,
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
