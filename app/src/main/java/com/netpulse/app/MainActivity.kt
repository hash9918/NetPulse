package com.netpulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.app.data.ThemeMode
import com.netpulse.app.ui.MainViewModel
import com.netpulse.app.ui.NetPulseAppScaffold
import com.netpulse.app.ui.theme.NetPulseTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single Activity – hosts the Compose Navigation graph and root Material 3 theme.
 *
 * Reads persisted onboarding state from DataStore via [MainViewModel].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (mainState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT  -> false
                ThemeMode.DARK   -> true
            }

            NetPulseTheme(
                darkTheme   = darkTheme,
                amoledBlack = mainState.amoledBlack,
            ) {
                when (val completed = mainState.isOnboardingCompleted) {
                    null -> {
                        // Brief empty background while DataStore reads the initial flag.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }
                    else -> {
                        NetPulseAppScaffold(
                            isOnboardingCompleted = completed,
                        )
                    }
                }
            }
        }
    }
}
