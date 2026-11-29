package com.netpulse.app.ui.usage

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.AppUsageEntry
import com.netpulse.app.data.AppUsagePeriod
import com.netpulse.app.data.AppUsageReader
import com.netpulse.app.data.AppUsageResult
import com.netpulse.app.data.DailyUsageEntity
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.UsageRepository
import com.netpulse.app.util.CsvExporter
import com.netpulse.app.util.DateUtils
import com.netpulse.app.util.UsageStatsPermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UsageViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
    settingsRepository: SettingsRepository,
    private val csvExporter: CsvExporter,
    private val appUsageReader: AppUsageReader,
    private val usageStatsPermissionChecker: UsageStatsPermissionChecker,
) : ViewModel() {

    private val activeTabFlow = MutableStateFlow(UsageViewTab.DAILY)
    private val selectedMonthFlow = MutableStateFlow(YearMonth.now())
    private val isExportingFlow = MutableStateFlow(false)

    private val appPeriodFlow = MutableStateFlow(AppUsagePeriod.TODAY)
    private val appFilterFlow = MutableStateFlow(AppUsageFilter.ALL)
    private val rawAppResultFlow = MutableStateFlow<AppUsageResult>(AppUsageResult.Loaded(emptyList()))
    private val isAppLoadingFlow = MutableStateFlow(false)

    private val _shareEvents = Channel<Intent>(Channel.BUFFERED)
    val shareEvents: Flow<Intent> = _shareEvents.receiveAsFlow()

    private val monthEntitiesFlow = selectedMonthFlow.flatMapLatest { month ->
        usageRepository.observeMonth(year = month.year, month = month.monthValue)
    }

    private data class DailyParams(
        val tab: UsageViewTab,
        val month: YearMonth,
        val entities: List<DailyUsageEntity>,
        val useBinary: Boolean,
        val isExporting: Boolean,
    )

    private data class AppParams(
        val period: AppUsagePeriod,
        val filter: AppUsageFilter,
        val result: AppUsageResult,
        val isLoading: Boolean,
    )

    private val dailyParamsFlow = combine(
        activeTabFlow,
        selectedMonthFlow,
        monthEntitiesFlow,
        settingsRepository.useBinaryUnits,
        isExportingFlow,
    ) { tab, month, entities, useBinary, isExporting ->
        DailyParams(tab, month, entities, useBinary, isExporting)
    }

    private val appParamsFlow = combine(
        appPeriodFlow,
        appFilterFlow,
        rawAppResultFlow,
        isAppLoadingFlow,
    ) { period, filter, result, isLoading ->
        AppParams(period, filter, result, isLoading)
    }

    val uiState: StateFlow<UsageUiState> = combine(
        dailyParamsFlow,
        appParamsFlow,
    ) { daily, app ->
        buildUiState(daily, app)
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UsageUiState(selectedMonth = selectedMonthFlow.value, isLoading = true),
    )

    fun selectTab(tab: UsageViewTab) {
        activeTabFlow.value = tab
        if (tab == UsageViewTab.BY_APP) {
            refreshAppUsage()
        }
    }

    fun selectAppPeriod(period: AppUsagePeriod) {
        if (appPeriodFlow.value == period) return
        appPeriodFlow.value = period
        refreshAppUsage()
    }

    fun selectAppFilter(filter: AppUsageFilter) {
        appFilterFlow.value = filter
    }

    fun refreshAppUsage() {
        viewModelScope.launch {
            isAppLoadingFlow.value = true
            try {
                rawAppResultFlow.value = appUsageReader.getAppUsage(appPeriodFlow.value)
            } finally {
                isAppLoadingFlow.value = false
            }
        }
    }

    fun buildUsageAccessSettingsIntent(): Intent =
        usageStatsPermissionChecker.buildUsageAccessSettingsIntent()

    fun exportSelectedMonth() {
        val current = uiState.value
        if (current.isExporting || current.days.isEmpty()) return

        viewModelScope.launch {
            isExportingFlow.value = true
            try {
                val uri = csvExporter.exportMonth(
                    month          = current.selectedMonth,
                    rows           = current.days,
                    useBinaryUnits = current.useBinaryUnits,
                )
                _shareEvents.send(csvExporter.buildShareIntent(current.selectedMonth, uri))
            } finally {
                isExportingFlow.value = false
            }
        }
    }

    fun previousMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.minusMonths(1)
    }

    fun nextMonth() {
        val currentMonth = YearMonth.now()
        val candidate = selectedMonthFlow.value.plusMonths(1)
        if (!candidate.isAfter(currentMonth)) {
            selectedMonthFlow.value = candidate
        }
    }

    fun selectMonth(yearMonth: YearMonth) {
        val currentMonth = YearMonth.now()
        selectedMonthFlow.value = if (yearMonth.isAfter(currentMonth)) currentMonth else yearMonth
    }

    private fun buildUiState(
        daily: DailyParams,
        app: AppParams,
    ): UsageUiState {
        val byDate = daily.entities.associateBy { it.date }
        val todayStr = DateUtils.today()
        val totalDays = DateUtils.daysInMonth(daily.month)
        val locale = Locale.getDefault()

        var mobileSum = 0L
        var wifiSum = 0L

        val rows = (1..totalDays).map { day ->
            val localDate = daily.month.atDay(day)
            val dateStr = localDate.format(DateUtils.DATE_FORMATTER)
            val entity = byDate[dateStr]

            val mobile = (entity?.mobileRx ?: 0L) + (entity?.mobileTx ?: 0L)
            val wifi = (entity?.wifiRx ?: 0L) + (entity?.wifiTx ?: 0L)
            mobileSum += mobile
            wifiSum += wifi

            val weekdayShort = localDate.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            val dayLabel = "${day.toString().padStart(2, '0')} · $weekdayShort"

            DailyUsageRow(
                date        = dateStr,
                dayOfMonth  = day,
                dayLabel    = dayLabel,
                mobileBytes = mobile,
                wifiBytes   = wifi,
                totalBytes  = mobile + wifi,
                isToday     = dateStr == todayStr,
            )
        }

        val (hasPerm, filteredApps) = when (val res = app.result) {
            AppUsageResult.PermissionMissing -> false to emptyList()
            is AppUsageResult.Loaded -> {
                val filtered = res.entries
                    .filter { entry -> bytesForFilter(entry, app.filter) > 0L }
                    .sortedByDescending { entry -> bytesForFilter(entry, app.filter) }
                true to filtered
            }
        }
        val appTotal = filteredApps.sumOf { bytesForFilter(it, app.filter) }

        val currentMonth = YearMonth.now()
        return UsageUiState(
            activeTab             = daily.tab,
            selectedMonth         = daily.month,
            canGoNext             = daily.month.isBefore(currentMonth),
            days                  = rows,
            monthlyMobileTotal    = mobileSum,
            monthlyWifiTotal      = wifiSum,
            monthlyGrandTotal     = mobileSum + wifiSum,
            useBinaryUnits        = daily.useBinary,
            isLoading             = false,
            isExporting           = daily.isExporting,
            appUsagePeriod        = app.period,
            appUsageFilter        = app.filter,
            appEntries            = filteredApps,
            appTotalBytes         = appTotal,
            hasAppUsagePermission = hasPerm,
            isAppUsageLoading     = app.isLoading,
        )
    }

    private fun bytesForFilter(entry: AppUsageEntry, filter: AppUsageFilter): Long = when (filter) {
        AppUsageFilter.ALL    -> entry.totalBytes
        AppUsageFilter.MOBILE -> entry.mobileTotal
        AppUsageFilter.WIFI   -> entry.wifiTotal
    }
}
