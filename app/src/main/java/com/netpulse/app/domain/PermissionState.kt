package com.netpulse.app.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.netpulse.app.util.UsageStatsPermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Permissions/exemptions NetPulse checks so the UI can guide the user through
 * granting any missing access.
 */
enum class MissingPermission {
    NOTIFICATIONS,
    USAGE_ACCESS,
    BATTERY_OPTIMIZATION,
}

/**
 * Snapshot of the three user-facing permission states required for full
 * NetPulse functionality.
 */
data class PermissionState(
    val hasNotificationPermission: Boolean,
    val hasUsageAccessPermission: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
) {
    /** `true` when all recommended permissions/exemptions are granted. */
    val allGranted: Boolean
        get() = hasNotificationPermission &&
            hasUsageAccessPermission &&
            isBatteryOptimizationIgnored

    /** Ordered list of permissions that are still missing. */
    val missingPermissions: List<MissingPermission>
        get() = buildList {
            if (!hasNotificationPermission) add(MissingPermission.NOTIFICATIONS)
            if (!hasUsageAccessPermission) add(MissingPermission.USAGE_ACCESS)
            if (!isBatteryOptimizationIgnored) add(MissingPermission.BATTERY_OPTIMIZATION)
        }
}

/**
 * Evaluates which permissions/exemptions (notifications, usage access, and
 * battery optimization exemption) are currently granted or missing.
 */
class CheckPermissionsUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageStatsPermissionChecker: UsageStatsPermissionChecker,
) {

    operator fun invoke(): PermissionState {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        val usageAccessGranted = usageStatsPermissionChecker.hasUsageAccess()

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName)
            ?: false

        return PermissionState(
            hasNotificationPermission    = notificationsGranted,
            hasUsageAccessPermission     = usageAccessGranted,
            isBatteryOptimizationIgnored = batteryIgnored,
        )
    }
}
