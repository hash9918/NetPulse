package com.netpulse.app.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.app.ui.components.AppCard
import com.netpulse.app.ui.theme.netPulseColors

/**
 * 3-step onboarding walkthrough: Notifications, Usage Access, and Battery Optimization.
 * Persists completion to DataStore before invoking [onComplete].
 */
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        askedNotificationOnce = true
        viewModel.refreshPermissions()
    }

    val stepCopy = rememberStepCopy(uiState.currentStep)
    val isLastStep = uiState.currentStep == OnboardingStep.BATTERY_OPTIMIZATION

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // ── Top: title + step dots ───────────────────────────────────────────
        Column {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                Text(
                    text  = "Step ${uiState.currentStep.index + 1} of ${uiState.totalSteps}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                StepDots(
                    total   = uiState.totalSteps,
                    current = uiState.currentStep.index,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text  = "Welcome to NetPulse",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text  = "Three quick permissions keep your speed monitor accurate and visible. Everything stays 100% offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            AnimatedContent(
                targetState    = uiState.currentStep,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label          = "onboarding_step",
            ) { step ->
                val copy = rememberStepCopy(step)
                val granted = when (step) {
                    OnboardingStep.NOTIFICATIONS        -> uiState.permissionState.hasNotificationPermission
                    OnboardingStep.USAGE_ACCESS         -> uiState.permissionState.hasUsageAccessPermission
                    OnboardingStep.BATTERY_OPTIMIZATION -> uiState.permissionState.isBatteryOptimizationIgnored
                }

                OnboardingStepCard(
                    icon        = copy.icon,
                    title       = copy.title,
                    description = copy.description,
                    isGranted   = granted,
                )
            }
        }

        // ── Bottom: primary action + Skip ────────────────────────────────────
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Button(
                onClick  = {
                    if (uiState.isCurrentStepGranted) {
                        viewModel.advanceOrFinish(onComplete)
                    } else {
                        when (uiState.currentStep) {
                            OnboardingStep.NOTIFICATIONS -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !askedNotificationOnce
                                ) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    launchSafely(context, viewModel.buildNotificationSettingsIntent())
                                }
                            }
                            OnboardingStep.USAGE_ACCESS -> {
                                launchSafely(context, viewModel.buildUsageAccessIntent())
                            }
                            OnboardingStep.BATTERY_OPTIMIZATION -> {
                                launchSafely(context, viewModel.buildBatteryOptimizationIntent())
                            }
                        }
                    }
                },
                enabled  = !uiState.isCompleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape    = RoundedCornerShape(16.dp),
            ) {
                val buttonLabel = when {
                    uiState.isCurrentStepGranted && isLastStep -> "Get Started"
                    uiState.isCurrentStepGranted               -> "Continue"
                    else                                       -> stepCopy.actionLabel
                }
                Text(
                    text  = buttonLabel,
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            TextButton(
                onClick  = { viewModel.advanceOrFinish(onComplete) },
                enabled  = !uiState.isCompleting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text  = if (isLastStep) "Skip for now" else "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
) {
    val downloadColor = MaterialTheme.netPulseColors.downloadColor

    AppCard {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector        = icon,
                    contentDescription = null,
                    tint               = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier           = Modifier
                        .padding(12.dp)
                        .size(24.dp),
                )
            }

            if (isGranted) {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector        = Icons.Rounded.CheckCircle,
                        contentDescription = "Granted",
                        tint               = downloadColor,
                        modifier           = Modifier.size(18.dp),
                    )
                    Text(
                        text  = "Enabled",
                        style = MaterialTheme.typography.labelMedium,
                        color = downloadColor,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text  = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text  = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepDots(
    total: Int,
    current: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            val active = index == current
            Box(
                modifier = Modifier
                    .size(width = if (active) 20.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
        }
    }
}

private data class StepCopy(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val actionLabel: String,
)

private fun rememberStepCopy(step: OnboardingStep): StepCopy = when (step) {
    OnboardingStep.NOTIFICATIONS -> StepCopy(
        icon        = Icons.Rounded.Notifications,
        title       = "Live Speed Notification",
        description = "Allows NetPulse to show real-time download and upload speeds in your status bar and notification shade while monitoring is active.",
        actionLabel = "Allow Notifications",
    )
    OnboardingStep.USAGE_ACCESS -> StepCopy(
        icon        = Icons.Rounded.DataUsage,
        title       = "Usage Access",
        description = "Lets NetPulse cross-check daily Mobile and Wi-Fi totals with Android's system counters so your monthly table stays accurate.",
        actionLabel = "Grant Usage Access",
    )
    OnboardingStep.BATTERY_OPTIMIZATION -> StepCopy(
        icon        = Icons.Rounded.BatteryChargingFull,
        title       = "Unrestricted Background",
        description = "Prevents Android from pausing the live speed meter when your screen turns off or the system enters battery-saving mode.",
        actionLabel = "Disable Battery Limit",
    )
}

private fun launchSafely(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
}
