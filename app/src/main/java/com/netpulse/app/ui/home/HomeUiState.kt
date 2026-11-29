package com.netpulse.app.ui.home

import com.netpulse.app.domain.SpeedSample

/**
 * Single immutable UI state for [HomeScreen].
 */
data class HomeUiState(
    val downBytesPerSec: Double = 0.0,
    val upBytesPerSec: Double = 0.0,
    val speedHistory: List<SpeedSample> = List(HISTORY_WINDOW_SECONDS) { SpeedSample.ZERO },
    val mobileRxToday: Long = 0L,
    val mobileTxToday: Long = 0L,
    val wifiRxToday: Long = 0L,
    val wifiTxToday: Long = 0L,
    val isMonitoring: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val useBits: Boolean = false,
    val useBinaryUnits: Boolean = true,
) {
    val mobileTotalToday: Long
        get() = mobileRxToday + mobileTxToday

    val wifiTotalToday: Long
        get() = wifiRxToday + wifiTxToday

    val totalBytesToday: Long
        get() = mobileTotalToday + wifiTotalToday

    companion object {
        const val HISTORY_WINDOW_SECONDS = 60
    }
}
