package com.netpulse.app.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.os.RemoteException
import com.netpulse.app.util.UsageStatsPermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AppUsagePeriod(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    THIS_MONTH("This Month"),
}

data class AppUsageEntry(
    val uid: Int,
    val appName: String,
    val packageName: String?,
    val isSpecialUid: Boolean,
    val mobileRx: Long,
    val mobileTx: Long,
    val wifiRx: Long,
    val wifiTx: Long,
) {
    val mobileTotal: Long get() = mobileRx + mobileTx
    val wifiTotal: Long get() = wifiRx + wifiTx
    val totalBytes: Long get() = mobileTotal + wifiTotal
}

sealed interface AppUsageResult {
    data object PermissionMissing : AppUsageResult
    data class Loaded(val entries: List<AppUsageEntry>) : AppUsageResult
}

/**
 * Queries per-UID Mobile and Wi-Fi usage from [NetworkStatsManager.querySummary]
 * and resolves human-readable app labels and package names for icon lookup.
 */
@Singleton
class AppUsageReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionChecker: UsageStatsPermissionChecker,
) {

    private class MutableUidStats {
        var mobileRx: Long = 0L
        var mobileTx: Long = 0L
        var wifiRx: Long = 0L
        var wifiTx: Long = 0L
    }

    suspend fun getAppUsage(period: AppUsagePeriod): AppUsageResult = withContext(Dispatchers.IO) {
        if (!permissionChecker.hasUsageAccess()) {
            return@withContext AppUsageResult.PermissionMissing
        }

        val statsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE)
            as? NetworkStatsManager ?: return@withContext AppUsageResult.Loaded(emptyList())

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val startDate = when (period) {
            AppUsagePeriod.TODAY       -> today
            AppUsagePeriod.LAST_7_DAYS -> today.minusDays(6)
            AppUsagePeriod.THIS_MONTH  -> today.withDayOfMonth(1)
        }
        val startMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = System.currentTimeMillis()
        if (endMillis <= startMillis) {
            return@withContext AppUsageResult.Loaded(emptyList())
        }

        val byUid = HashMap<Int, MutableUidStats>()

        val ok = try {
            @Suppress("DEPRECATION")
            collectTransport(
                statsManager = statsManager,
                networkType  = ConnectivityManager.TYPE_MOBILE,
                startMillis  = startMillis,
                endMillis    = endMillis,
                isWifi       = false,
                byUid        = byUid,
            )
            @Suppress("DEPRECATION")
            collectTransport(
                statsManager = statsManager,
                networkType  = ConnectivityManager.TYPE_WIFI,
                startMillis  = startMillis,
                endMillis    = endMillis,
                isWifi       = true,
                byUid        = byUid,
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: RemoteException) {
            false
        }

        if (!ok) {
            return@withContext AppUsageResult.PermissionMissing
        }

        val pm = context.packageManager
        val entries = byUid.entries
            .mapNotNull { (uid, stats) ->
                val total = stats.mobileRx + stats.mobileTx + stats.wifiRx + stats.wifiTx
                if (total <= 0L) return@mapNotNull null

                val (name, pkg, isSpecial) = resolveUidMetadata(pm, uid)
                AppUsageEntry(
                    uid          = uid,
                    appName      = name,
                    packageName  = pkg,
                    isSpecialUid = isSpecial,
                    mobileRx     = stats.mobileRx,
                    mobileTx     = stats.mobileTx,
                    wifiRx       = stats.wifiRx,
                    wifiTx       = stats.wifiTx,
                )
            }
            .sortedByDescending { it.totalBytes }

        AppUsageResult.Loaded(entries)
    }

    private fun collectTransport(
        statsManager: NetworkStatsManager,
        networkType: Int,
        startMillis: Long,
        endMillis: Long,
        isWifi: Boolean,
        byUid: MutableMap<Int, MutableUidStats>,
    ) {
        val networkStats: NetworkStats = statsManager.querySummary(
            networkType,
            null,
            startMillis,
            endMillis,
        )
        try {
            val bucket = NetworkStats.Bucket()
            while (networkStats.hasNextBucket()) {
                if (!networkStats.getNextBucket(bucket)) continue
                val uid = bucket.uid
                if (uid == NetworkStats.Bucket.UID_ALL) continue

                val rx = bucket.rxBytes.coerceAtLeast(0L)
                val tx = bucket.txBytes.coerceAtLeast(0L)
                if (rx == 0L && tx == 0L) continue

                val acc = byUid.getOrPut(uid) { MutableUidStats() }
                if (isWifi) {
                    acc.wifiRx += rx
                    acc.wifiTx += tx
                } else {
                    acc.mobileRx += rx
                    acc.mobileTx += tx
                }
            }
        } finally {
            networkStats.close()
        }
    }

    private data class UidMetadata(
        val appName: String,
        val packageName: String?,
        val isSpecialUid: Boolean,
    )

    private fun resolveUidMetadata(pm: PackageManager, uid: Int): UidMetadata {
        when (uid) {
            NetworkStats.Bucket.UID_REMOVED   -> return UidMetadata("Removed Apps", null, true)
            NetworkStats.Bucket.UID_TETHERING -> return UidMetadata("Hotspot & Tethering", null, true)
            0                                 -> return UidMetadata("OS / Kernel", null, true)
            Process.SYSTEM_UID                -> return UidMetadata("Android System", null, true)
        }

        val packages = pm.getPackagesForUid(uid)
        if (!packages.isNullOrEmpty()) {
            // If multiple packages share a UID, prefer one with a launcher activity
            val primaryPkg = packages.firstOrNull { pm.getLaunchIntentForPackage(it) != null }
                ?: packages.first()
            val label = runCatching {
                val appInfo = getApplicationInfoCompat(pm, primaryPkg)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrNull()

            if (!label.isNullOrBlank()) {
                return UidMetadata(
                    appName      = if (packages.size > 1) "$label (+${packages.size - 1})" else label,
                    packageName  = primaryPkg,
                    isSpecialUid = false,
                )
            }
            return UidMetadata(primaryPkg, primaryPkg, false)
        }

        val fallbackName = pm.getNameForUid(uid) ?: "System UID $uid"
        return UidMetadata(fallbackName, null, true)
    }

    private fun getApplicationInfoCompat(pm: PackageManager, packageName: String): ApplicationInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }
}
