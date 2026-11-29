package com.netpulse.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.AppSettings
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.SpeedUnit
import com.netpulse.app.data.StatusBarMode
import com.netpulse.app.data.ThemeMode
import com.netpulse.app.data.UpdateInterval
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppSettings(),
    )

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch { settingsRepository.setSpeedUnit(unit) }
    }

    fun setStatusBarMode(mode: StatusBarMode) {
        viewModelScope.launch { settingsRepository.setStatusBarMode(mode) }
    }

    fun setUpdateInterval(interval: UpdateInterval) {
        viewModelScope.launch { settingsRepository.setUpdateInterval(interval) }
    }

    fun setShowOnLockScreen(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowOnLockScreen(show) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setAmoledBlack(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAmoledBlack(enabled) }
    }

    fun setUseBinaryUnits(useBinary: Boolean) {
        viewModelScope.launch { settingsRepository.setUseBinaryUnits(useBinary) }
    }
}
