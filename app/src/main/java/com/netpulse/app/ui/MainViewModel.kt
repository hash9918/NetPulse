package com.netpulse.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.ThemeMode
import com.netpulse.app.data.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class MainUiState(
    val isOnboardingCompleted: Boolean? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
)

/**
 * Root ViewModel providing persisted onboarding and theme state to [com.netpulse.app.MainActivity].
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = combine(
        userPreferencesRepository.isOnboardingCompleted,
        settingsRepository.settings,
    ) { completed, settings ->
        MainUiState(
            isOnboardingCompleted = completed,
            themeMode             = settings.themeMode,
            amoledBlack           = settings.amoledBlack,
        )
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )
}
