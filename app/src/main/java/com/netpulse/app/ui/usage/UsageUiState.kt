package com.netpulse.app.ui.usage

import java.time.YearMonth

/**
 * Single calendar day row for the monthly usage table and bar chart.
 */
data class DailyUsageRow(
    val date: String,
    val dayOfMonth: Int,
    val dayLabel: String,
    val mobileBytes: Long,
    val wifiBytes: Long,
    val totalBytes: Long,
    val isToday: Boolean,
)

/**
 * Immutable UI state for [UsageScreen].
 */
data class UsageUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val canGoNext: Boolean = false,
    val days: List<DailyUsageRow> = emptyList(),
    val monthlyMobileTotal: Long = 0L,
    val monthlyWifiTotal: Long = 0L,
    val monthlyGrandTotal: Long = 0L,
    val useBinaryUnits: Boolean = true,
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
) {
    val isEmpty: Boolean
        get() = !isLoading && monthlyGrandTotal == 0L
}
