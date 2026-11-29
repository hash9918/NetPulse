package com.netpulse.app.service

import com.netpulse.app.domain.SpeedSample
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Singleton hot-flow that the UI observes for real-time speed data and
 * service active state without polling `ActivityManager`.
 */
@Singleton
class SpeedRepository @Inject constructor() {

    private val _speedFlow = MutableStateFlow(SpeedSample.ZERO)
    val speedFlow: StateFlow<SpeedSample> = _speedFlow.asStateFlow()

    private val _isMonitoringFlow = MutableStateFlow(false)
    val isMonitoringFlow: StateFlow<Boolean> = _isMonitoringFlow.asStateFlow()

    internal fun updateSpeed(sample: SpeedSample) {
        _speedFlow.value = sample
    }

    internal fun updateMonitoring(running: Boolean) {
        _isMonitoringFlow.value = running
    }
}
