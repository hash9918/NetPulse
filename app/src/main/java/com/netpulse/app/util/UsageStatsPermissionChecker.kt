package com.netpulse.app.util

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks whether the special `PACKAGE_USAGE_STATS` AppOps permission is granted
 * and builds the system Settings intent to request it.
 *
 * `PACKAGE_USAGE_STATS` is an AppOps-gated permission: it cannot be requested
 * via the standard runtime permission dialog (`ActivityCompat.requestPermissions`).
 * The user must enable it manually in **Settings → Apps → Special app access → Usage access**.
 */
@Singleton
class UsageStatsPermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Returns `true` if the user has granted Usage Access (`OPSTR_GET_USAGE_STATS`)
     * to this application.
     *
     * Uses [AppOpsManager.unsafeCheckOpNoThrow] on API 29+ (Android 10+) and
     * falls back to the deprecated [AppOpsManager.checkOpNoThrow] on API 26–28.
     */
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false

        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }

        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    /**
     * Builds an [Intent] to open the system Usage Access settings screen.
     *
     * On API 29+ some devices support deep-linking directly to this app's toggle
     * via a `package:` URI. Because certain OEM skins throw [android.content.ActivityNotFoundException]
     * when a data URI is attached to [Settings.ACTION_USAGE_ACCESS_SETTINGS], we
     * verify resolution first and fall back to the general Usage Access list.
     */
    fun buildUsageAccessSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            if (packageIntent.resolveActivity(context.packageManager) != null) {
                return packageIntent
            }
        }
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
}
