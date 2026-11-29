package com.netpulse.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.netpulse.app.MainActivity
import com.netpulse.app.data.AppSettings
import com.netpulse.app.data.SpeedUnit
import com.netpulse.app.data.StatusBarMode
import com.netpulse.app.domain.SpeedSample
import com.netpulse.app.util.ByteFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds the persistent foreground [Notification] shown while speed monitoring
 * is active.
 *
 * Optimizations:
 * - Caches [PendingIntent]s and the "Stop" [NotificationCompat.Action] once
 *   instead of making Binder calls / allocations on every tick.
 * - Caches the last rendered [IconCompat] by `(numberText, unitText)` so steady
 *   or idle (`0 B/s`) speeds do not re-render or copy bitmaps.
 * - Exposes [buildIfChanged] so [SpeedMonitorService] skips redundant
 *   `NotificationManager.notify` Binder IPC when nothing visible changed.
 */
@Singleton
class SpeedNotificationBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val iconRenderer: StatusBarIconRenderer,
) {

    companion object {
        const val CHANNEL_ID      = "speed_monitor_live"
        const val NOTIFICATION_ID = 1_001
        private const val LEGACY_CHANNEL_ID = "speed_monitor"
    }

    private data class NotificationKey(
        val downStr: String,
        val upStr: String,
        val isWifi: Boolean,
        val numText: String,
        val unitText: String,
        val showOnLockScreen: Boolean,
    )

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val stopIntent: PendingIntent by lazy {
        PendingIntent.getService(
            context,
            0,
            Intent(context, SpeedMonitorService::class.java).apply {
                action = SpeedMonitorService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val openAppIntent: PendingIntent by lazy {
        PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val stopAction: NotificationCompat.Action by lazy {
        NotificationCompat.Action.Builder(null, "Stop", stopIntent).build()
    }

    private var lastIconNum: String? = null
    private var lastIconUnit: String? = null
    private var lastIcon: IconCompat? = null
    private var lastPostedKey: NotificationKey? = null

    init {
        createChannel()
    }

    private fun createChannel() {
        notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID)

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Speed in Status Bar",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description          = "Shows real-time internet speed in the status bar"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun build(
        sample: SpeedSample,
        isWifi: Boolean,
        settings: AppSettings = AppSettings(),
    ): Notification {
        val key = computeKey(sample, isWifi, settings)
        lastPostedKey = key
        return buildFromKey(key)
    }

    /**
     * Builds and returns a new [Notification] only when its visible text, icon,
     * network label, or lock-screen visibility changed since the previous call.
     * Returns `null` when identical so callers can skip `notify()` Binder IPC.
     */
    fun buildIfChanged(
        sample: SpeedSample,
        isWifi: Boolean,
        settings: AppSettings = AppSettings(),
    ): Notification? {
        val key = computeKey(sample, isWifi, settings)
        if (key == lastPostedKey) return null
        lastPostedKey = key
        return buildFromKey(key)
    }

    internal fun resetCache() {
        lastPostedKey = null
    }

    private fun computeKey(
        sample: SpeedSample,
        isWifi: Boolean,
        settings: AppSettings,
    ): NotificationKey {
        val useBits = settings.speedUnit == SpeedUnit.BITS
        val downStr = ByteFormatter.formatSpeed(sample.downBytesPerSec, useBits = useBits)
        val upStr   = ByteFormatter.formatSpeed(sample.upBytesPerSec, useBits = useBits)

        val iconSpeedBytesPerSec = when (settings.statusBarMode) {
            StatusBarMode.AUTO     -> maxOf(sample.downBytesPerSec, sample.upBytesPerSec)
            StatusBarMode.DOWNLOAD -> sample.downBytesPerSec
            StatusBarMode.UPLOAD   -> sample.upBytesPerSec
            StatusBarMode.TOTAL    -> sample.downBytesPerSec + sample.upBytesPerSec
        }
        val (numText, unitText) = ByteFormatter.formatForStatusBar(
            bytesPerSec = iconSpeedBytesPerSec,
            useBits     = useBits,
        )

        return NotificationKey(
            downStr          = downStr,
            upStr            = upStr,
            isWifi           = isWifi,
            numText          = numText,
            unitText         = unitText,
            showOnLockScreen = settings.showOnLockScreen,
        )
    }

    private fun buildFromKey(key: NotificationKey): Notification {
        val icon = if (key.numText == lastIconNum && key.unitText == lastIconUnit && lastIcon != null) {
            lastIcon!!
        } else {
            val fresh = IconCompat.createWithBitmap(iconRenderer.render(key.numText, key.unitText))
            lastIconNum = key.numText
            lastIconUnit = key.unitText
            lastIcon = fresh
            fresh
        }

        val netStr = if (key.isWifi) "Wi\u2011Fi" else "Mobile"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle("↓ ${key.downStr}")
            .setContentText("↑ ${key.upStr} · $netStr")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(
                if (key.showOnLockScreen) NotificationCompat.VISIBILITY_PUBLIC
                else NotificationCompat.VISIBILITY_SECRET
            )
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
            .addAction(stopAction)
            .build()
    }
}
