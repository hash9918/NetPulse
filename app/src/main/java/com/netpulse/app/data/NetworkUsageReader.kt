package com.netpulse.app.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.RemoteException
import com.netpulse.app.util.UsageStatsPermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of today's device-wide network usage returned by [NetworkUsageReader].
 */
data class NetworkUsageSnapshot(
    val mobileRx: Long,
    val mobileTx: Long,
    val wifiRx: Long,
    val wifiTx: Long,
)

/**
 * Reads accurate device-wide network usage for the current local calendar day
 * using [NetworkStatsManager.querySummaryForDevice].
 *
 * ### Permission requirement
 * Requires `PACKAGE_USAGE_STATS` (Usage Access). If missing, [getTodayUsage]
 * immediately returns `null` rather than throwing or returning misleading zeros.
 *
 * ### `subscriberId` and Android-version differences for mobile queries
 * - **Wi-Fi ([ConnectivityManager.TYPE_WIFI]):** `subscriberId` is not applicable;
 *   passing `null` queries all Wi-Fi usage.
 * - **Mobile ([ConnectivityManager.TYPE_MOBILE]):**
 *   - **API 29+ (Android 10+):** Third-party apps cannot read the SIM's IMSI via
 *     `TelephonyManager.getSubscriberId()` (it requires `READ_PRIVILEGED_PHONE_STATE`
 *     and throws `SecurityException`). Passing `subscriberId = null` acts as a
 *     wildcard and aggregates mobile traffic across active mobile subscriptions.
 *   - **API 26–28 (Android 8.0–9.0):** Historically, some devices expected the
 *     actual IMSI from `TelephonyManager.getSubscriberId()` (requiring the
 *     sensitive `READ_PHONE_STATE` permission). NetPulse deliberately does not
 *     request `READ_PHONE_STATE` and passes `subscriberId = null`.
 *     **Note:** UNSURE whether `subscriberId = null` returns non-zero mobile
 *     totals on all OEM devices running API 26–28; on devices where it returns 0,
 *     the real-time `TrafficStats` tracking in `SpeedMonitorService` remains the
 *     primary data source.
 */
@Singleton
class NetworkUsageReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionChecker: UsageStatsPermissionChecker,
) {

    /**
     * Returns mobile and Wi-Fi Rx/Tx bytes from local midnight today up to now,
     * or `null` if Usage Access permission is not granted or the system query fails.
     */
    fun getTodayUsage(): NetworkUsageSnapshot? {
        if (!permissionChecker.hasUsageAccess()) {
            return null
        }

        val statsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE)
            as? NetworkStatsManager ?: return null

        val zone = ZoneId.systemDefault()
        val startMillis = LocalDate.now(zone)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val endMillis = System.currentTimeMillis()

        if (endMillis <= startMillis) {
            return NetworkUsageSnapshot(0L, 0L, 0L, 0L)
        }

        return try {
            @Suppress("DEPRECATION")
            val mobileBucket: NetworkStats.Bucket? = statsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                startMillis,
                endMillis,
            )

            @Suppress("DEPRECATION")
            val wifiBucket: NetworkStats.Bucket? = statsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_WIFI,
                null,
                startMillis,
                endMillis,
            )

            NetworkUsageSnapshot(
                mobileRx = mobileBucket?.rxBytes?.coerceAtLeast(0L) ?: 0L,
                mobileTx = mobileBucket?.txBytes?.coerceAtLeast(0L) ?: 0L,
                wifiRx   = wifiBucket?.rxBytes?.coerceAtLeast(0L) ?: 0L,
                wifiTx   = wifiBucket?.txBytes?.coerceAtLeast(0L) ?: 0L,
            )
        } catch (_: SecurityException) {
            null
        } catch (_: RemoteException) {
            null
        }
    }
}
