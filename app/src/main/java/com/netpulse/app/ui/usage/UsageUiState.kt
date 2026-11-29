package com.netpulse.app.ui.usage

import com.netpulse.app.data.AppUsageEntry
import com.netpulse.app.data.AppUsagePeriod
import java.time.YearMonth

enum class UsageViewTab(val label: String) {
    DAILY("Daily"),
    BY_APP("By App"),
}

enum class AppUsageFilter(val label: String) {
    ALL("All"),
    MOBILE("Mobile"),
    WIFI("Wi\u2011Fi"),
}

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
    val activeTab: UsageViewTab = UsageViewTab.DAILY,
    val selectedMonth: YearMonth = YearMonth.now(),
    val canGoNext: Boolean = false,
    val days: List<DailyUsageRow> = emptyList(),
    val monthlyMobileTotal: Long = 0L,
    val monthlyWifiTotal: Long = 0L,
    val monthlyGrandTotal: Long = 0L,
    val useBinaryUnits: Boolean = true,
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
    // Per-App tab state
    val appUsagePeriod: AppUsagePeriod = AppUsagePeriod.TODAY,
    val appUsageFilter: AppUsageFilter = AppUsageFilter.ALL,
    val appEntries: List<AppUsageEntry> = emptyList(),
    val appTotalBytes: Long = 0L,
    val hasAppUsagePermission: Boolean = true,
    val isAppUsageLoading: Boolean = false,
) {
    val isEmpty: Boolean
        get() = !isLoading && monthlyGrandTotal == 0L
}
