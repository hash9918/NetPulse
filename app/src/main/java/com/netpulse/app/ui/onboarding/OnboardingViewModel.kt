package com.netpulse.app.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.UserPreferencesRepository
import com.netpulse.app.domain.CheckPermissionsUseCase
import com.netpulse.app.domain.PermissionState
import com.netpulse.app.util.UsageStatsPermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep(val index: Int) {
    NOTIFICATIONS(0),
    USAGE_ACCESS(1),
    BATTERY_OPTIMIZATION(2),
}

data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.NOTIFICATIONS,
    val permissionState: PermissionState = PermissionState(
        hasNotificationPermission    = false,
        hasUsageAccessPermission     = false,
        isBatteryOptimizationIgnored = false,
    ),
    val isCompleting: Boolean = false,
) {
    val totalSteps: Int get() = OnboardingStep.entries.size

    val isCurrentStepGranted: Boolean
        get() = when (currentStep) {
            OnboardingStep.NOTIFICATIONS        -> permissionState.hasNotificationPermission
            OnboardingStep.USAGE_ACCESS         -> permissionState.hasUsageAccessPermission
            OnboardingStep.BATTERY_OPTIMIZATION -> permissionState.isBatteryOptimizationIgnored
        }
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val checkPermissionsUseCase: CheckPermissionsUseCase,
    private val usageStatsPermissionChecker: UsageStatsPermissionChecker,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(permissionState = checkPermissionsUseCase()),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun refreshPermissions() {
        _uiState.update { state ->
            state.copy(permissionState = checkPermissionsUseCase())
        }
    }

    fun advanceOrFinish(onFinished: () -> Unit) {
        val nextIndex = _uiState.value.currentStep.index + 1
        val nextStep  = OnboardingStep.entries.getOrNull(nextIndex)
        if (nextStep != null) {
            _uiState.update { it.copy(currentStep = nextStep) }
        } else {
            completeOnboarding(onFinished)
        }
    }

    fun completeOnboarding(onFinished: () -> Unit) {
        if (_uiState.value.isCompleting) return
        _uiState.update { it.copy(isCompleting = true) }
        viewModelScope.launch {
            userPreferencesRepository.setMonitoringEnabled(true)
            userPreferencesRepository.setOnboardingCompleted(true)
            onFinished()
        }
    }

    fun buildUsageAccessIntent(): Intent =
        usageStatsPermissionChecker.buildUsageAccessSettingsIntent()

    fun buildNotificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }

    fun buildBatteryOptimizationIntent(): Intent {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        return if (directIntent.resolveActivity(context.packageManager) != null) {
            directIntent
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
    }
}
