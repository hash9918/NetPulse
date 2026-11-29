package com.netpulse.app.ui.usage

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.DailyUsageEntity
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.UsageRepository
import com.netpulse.app.util.CsvExporter
import com.netpulse.app.util.DateUtils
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
) : ViewModel() {

    private val selectedMonthFlow = MutableStateFlow(YearMonth.now())
    private val isExportingFlow = MutableStateFlow(false)

    private val _shareEvents = Channel<Intent>(Channel.BUFFERED)
    val shareEvents: Flow<Intent> = _shareEvents.receiveAsFlow()

    private val monthEntitiesFlow = selectedMonthFlow.flatMapLatest { month ->
        usageRepository.observeMonth(year = month.year, month = month.monthValue)
    }

    val uiState: StateFlow<UsageUiState> = combine(
        selectedMonthFlow,
        monthEntitiesFlow,
        settingsRepository.useBinaryUnits,
        isExportingFlow,
    ) { month, entities, useBinary, isExporting ->
        buildUiState(
            month       = month,
            entities    = entities,
            useBinary   = useBinary,
            isExporting = isExporting,
        )
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UsageUiState(selectedMonth = selectedMonthFlow.value, isLoading = true),
    )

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
        month: YearMonth,
        entities: List<DailyUsageEntity>,
        useBinary: Boolean,
        isExporting: Boolean,
    ): UsageUiState {
        val byDate = entities.associateBy { it.date }
        val todayStr = DateUtils.today()
        val totalDays = DateUtils.daysInMonth(month)
        val locale = Locale.getDefault()

        var mobileSum = 0L
        var wifiSum = 0L

        val rows = (1..totalDays).map { day ->
            val localDate = month.atDay(day)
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

        val currentMonth = YearMonth.now()
        return UsageUiState(
            selectedMonth      = month,
            canGoNext          = month.isBefore(currentMonth),
            days               = rows,
            monthlyMobileTotal = mobileSum,
            monthlyWifiTotal   = wifiSum,
            monthlyGrandTotal  = mobileSum + wifiSum,
            useBinaryUnits     = useBinary,
            isLoading          = false,
            isExporting        = isExporting,
        )
    }
}
