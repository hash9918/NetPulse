package com.netpulse.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.app.data.SpeedUnit
import com.netpulse.app.data.StatusBarMode
import com.netpulse.app.data.ThemeMode
import com.netpulse.app.data.UpdateInterval
import com.netpulse.app.ui.components.AppCard
import com.netpulse.app.ui.components.SectionTitle

/**
 * Grouped settings screen backed by DataStore via [SettingsViewModel].
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text  = "Settings",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // ── Units ─────────────────────────────────────────────────────────────
        SectionTitle(title = "Units")

        AppCard {
            OptionRow(
                title       = "Speed unit",
                subtitle    = "Notification and live speed format",
                options     = listOf(
                    SpeedUnit.BYTES to "Bytes (MB/s)",
                    SpeedUnit.BITS  to "Bits (Mbps)",
                ),
                selected    = settings.speedUnit,
                onSelect    = viewModel::setSpeedUnit,
            )

            SettingsDivider()

            OptionRow(
                title       = "Data usage base",
                subtitle    = "Monthly totals and daily table calculation",
                options     = listOf(
                    true  to "Binary (1024)",
                    false to "Decimal (1000)",
                ),
                selected    = settings.useBinaryUnits,
                onSelect    = viewModel::setUseBinaryUnits,
            )
        }

        // ── Notification & Status Bar ─────────────────────────────────────────
        SectionTitle(title = "Notification & Status Bar")

        AppCard {
            OptionRow(
                title       = "Status bar icon",
                subtitle    = "Auto shows whichever is higher (download or upload)",
                options     = listOf(
                    StatusBarMode.AUTO     to "Auto",
                    StatusBarMode.DOWNLOAD to "Down",
                    StatusBarMode.UPLOAD   to "Up",
                    StatusBarMode.TOTAL    to "Total",
                ),
                selected    = settings.statusBarMode,
                onSelect    = viewModel::setStatusBarMode,
            )

            SettingsDivider()

            OptionRow(
                title       = "Update interval",
                subtitle    = "How often speed is sampled",
                options     = listOf(
                    UpdateInterval.ONE_SECOND  to "1s",
                    UpdateInterval.TWO_SECONDS to "2s",
                ),
                selected    = settings.updateInterval,
                onSelect    = viewModel::setUpdateInterval,
            )

            SettingsDivider()

            SwitchRow(
                title           = "Show on lock screen",
                subtitle        = "Display live speed notification when locked",
                checked         = settings.showOnLockScreen,
                onCheckedChange = viewModel::setShowOnLockScreen,
            )
        }

        // ── Appearance ────────────────────────────────────────────────────────
        SectionTitle(title = "Appearance")

        AppCard {
            OptionRow(
                title       = "Theme",
                subtitle    = "Follows system by default",
                options     = listOf(
                    ThemeMode.SYSTEM to "System",
                    ThemeMode.LIGHT  to "Light",
                    ThemeMode.DARK   to "Dark",
                ),
                selected    = settings.themeMode,
                onSelect    = viewModel::setThemeMode,
            )

            SettingsDivider()

            SwitchRow(
                title           = "AMOLED true black",
                subtitle        = "Pure black surfaces when dark theme is active",
                checked         = settings.amoledBlack,
                onCheckedChange = viewModel::setAmoledBlack,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun <T> OptionRow(
    title: String,
    subtitle: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(
            text  = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text  = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                        .clickable { onSelect(value) }
                        .padding(vertical = 9.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text     = label,
                        style    = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color    = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text  = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text  = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked         = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier  = Modifier.padding(vertical = 16.dp),
        thickness = 0.5.dp,
        color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    )
}
