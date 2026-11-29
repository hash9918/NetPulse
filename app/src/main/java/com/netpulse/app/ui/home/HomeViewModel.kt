package com.netpulse.app.ui.home

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.SpeedUnit
import com.netpulse.app.data.UsageRepository
import com.netpulse.app.data.UserPreferencesRepository
import com.netpulse.app.domain.CheckPermissionsUseCase
import com.netpulse.app.domain.SpeedSample
import com.netpulse.app.service.SpeedMonitorService
import com.netpulse.app.service.SpeedRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val speedRepository: SpeedRepository,
    private val usageRepository: UsageRepository,
    private val checkPermissionsUseCase: CheckPermissionsUseCase,
    private val userPreferencesRepository: UserPreferencesRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val currentDateFlow = MutableStateFlow(LocalDate.now())
    private val hasNotificationPermissionFlow = MutableStateFlow(
        checkPermissionsUseCase().hasNotificationPermission,
    )

    private val todayUsageFlow = currentDateFlow.flatMapLatest { date ->
        usageRepository.observeDay(date)
    }

    /**
     * Lifecycle-scoped 60-second ring buffer driven only while monitoring is active
     * and the UI is actively subscribed ([SharingStarted.WhileSubscribed]).
     * Eliminates background polling and `ActivityManager.getRunningServices` IPC.
     */
    private val speedHistoryFlow: Flow<List<SpeedSample>> =
        speedRepository.isMonitoringFlow.flatMapLatest { running ->
            if (!running) {
                flow {
                    emit(List(HomeUiState.HISTORY_WINDOW_SECONDS) { SpeedSample.ZERO })
                }
            } else {
                flow {
                    val ring = ArrayDeque<SpeedSample>(HomeUiState.HISTORY_WINDOW_SECONDS)
                    repeat(HomeUiState.HISTORY_WINDOW_SECONDS) { ring.addLast(SpeedSample.ZERO) }
                    while (true) {
                        val today = LocalDate.now()
                        if (currentDateFlow.value != today) {
                            currentDateFlow.value = today
                        }
                        ring.removeFirst()
                        ring.addLast(speedRepository.speedFlow.value)
                        emit(ring.toList())
                        delay(TICK_INTERVAL_MS)
                    }
                }
            }
        }

    val uiState: StateFlow<HomeUiState> = combine(
        speedRepository.speedFlow,
        speedHistoryFlow,
        todayUsageFlow,
        speedRepository.isMonitoringFlow,
        combine(hasNotificationPermissionFlow, settingsRepository.settings) { hasPerm, settings ->
            hasPerm to settings
        },
    ) { speed, history, usage, isMonitoring, (hasNotifPerm, settings) ->
        HomeUiState(
            downBytesPerSec           = if (isMonitoring) speed.downBytesPerSec else 0.0,
            upBytesPerSec             = if (isMonitoring) speed.upBytesPerSec else 0.0,
            speedHistory              = history,
            mobileRxToday             = usage?.mobileRx ?: 0L,
            mobileTxToday             = usage?.mobileTx ?: 0L,
            wifiRxToday               = usage?.wifiRx ?: 0L,
            wifiTxToday               = usage?.wifiTx ?: 0L,
            isMonitoring              = isMonitoring,
            hasNotificationPermission = hasNotifPerm,
            useBits                   = settings.speedUnit == SpeedUnit.BITS,
            useBinaryUnits            = settings.useBinaryUnits,
        )
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(
            isMonitoring              = speedRepository.isMonitoringFlow.value,
            hasNotificationPermission = hasNotificationPermissionFlow.value,
        ),
    )

    init {
        ensureMonitoringIfEnabled()
    }

    private fun ensureMonitoringIfEnabled() {
        viewModelScope.launch {
            if (userPreferencesRepository.isMonitoringEnabled.first() &&
                !speedRepository.isMonitoringFlow.value
            ) {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, SpeedMonitorService::class.java),
                )
            }
        }
    }

    fun refreshStatus() {
        currentDateFlow.value = LocalDate.now()
        hasNotificationPermissionFlow.value = checkPermissionsUseCase().hasNotificationPermission
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        if (enabled) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, SpeedMonitorService::class.java),
            )
        } else {
            context.stopService(Intent(context, SpeedMonitorService::class.java))
        }
        hasNotificationPermissionFlow.value = checkPermissionsUseCase().hasNotificationPermission
        viewModelScope.launch {
            userPreferencesRepository.setMonitoringEnabled(enabled)
        }
    }

    private companion object {
        const val TICK_INTERVAL_MS = 1_000L
    }
}
