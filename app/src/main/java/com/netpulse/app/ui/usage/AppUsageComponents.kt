package com.netpulse.app.ui.usage

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.netpulse.app.data.AppUsageEntry
import com.netpulse.app.data.AppUsagePeriod
import com.netpulse.app.ui.components.AppCard
import com.netpulse.app.ui.theme.netPulseColors
import com.netpulse.app.util.ByteFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun UsageTabSwitcher(
    activeTab: UsageViewTab,
    onSelectTab: (UsageViewTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        UsageViewTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text  = tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
fun AppUsageControlsCard(
    selectedPeriod: AppUsagePeriod,
    selectedFilter: AppUsageFilter,
    onSelectPeriod: (AppUsagePeriod) -> Unit,
    onSelectFilter: (AppUsageFilter) -> Unit,
) {
    AppCard(contentPadding = PaddingValues(14.dp)) {
        PillSelectorRow(
            options  = AppUsagePeriod.entries.map { it to it.label },
            selected = selectedPeriod,
            onSelect = onSelectPeriod,
        )

        Spacer(modifier = Modifier.height(10.dp))

        PillSelectorRow(
            options  = AppUsageFilter.entries.map { it to it.label },
            selected = selectedFilter,
            onSelect = onSelectFilter,
        )
    }
}

@Composable
private fun <T> PillSelectorRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 7.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text     = label,
                    style    = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color    = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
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

@Composable
fun AppUsagePermissionCard(
    onGrantClick: () -> Unit,
) {
    AppCard {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector        = Icons.Rounded.DataUsage,
                    contentDescription = null,
                    tint               = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier           = Modifier
                        .padding(10.dp)
                        .size(22.dp),
                )
            }
            Column {
                Text(
                    text  = "Usage Access Needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text  = "Required by Android to read per-app Mobile and Wi‑Fi totals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick  = onGrantClick,
            modifier = Modifier.fillMaxWidth(),
            shape    = RoundedCornerShape(14.dp),
        ) {
            Text(text = "Grant Usage Access", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun AppUsageSummaryCard(
    period: AppUsagePeriod,
    filter: AppUsageFilter,
    appCount: Int,
    totalBytes: Long,
    useBinaryUnits: Boolean,
) {
    AppCard {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.Bottom,
        ) {
            Column {
                Text(
                    text  = "${period.label} · ${filter.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text  = ByteFormatter.formatBytes(totalBytes, useBinary = useBinaryUnits),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text  = "$appCount apps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AppUsageLoadingCard() {
    AppCard {
        Box(
            modifier         = Modifier
                .fillMaxWidth()
                .height(100.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(strokeWidth = 2.5.dp)
        }
    }
}

@Composable
fun AppUsageEmptyCard(period: AppUsagePeriod) {
    AppCard {
        Box(
            modifier         = Modifier
                .fillMaxWidth()
                .height(100.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text  = "No per-app traffic recorded for ${period.label.lowercase()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AppUsageRowCard(
    entry: AppUsageEntry,
    filter: AppUsageFilter,
    maxBytesInList: Long,
    useBinaryUnits: Boolean,
    onClick: () -> Unit,
) {
    val semanticColors = MaterialTheme.netPulseColors
    val displayBytes = when (filter) {
        AppUsageFilter.ALL    -> entry.totalBytes
        AppUsageFilter.MOBILE -> entry.mobileTotal
        AppUsageFilter.WIFI   -> entry.wifiTotal
    }
    val fraction = if (maxBytesInList > 0L) {
        (displayBytes.toFloat() / maxBytesInList.toFloat()).coerceIn(0.02f, 1f)
    } else {
        0f
    }
    val barColor = when (filter) {
        AppUsageFilter.MOBILE -> semanticColors.uploadColor
        AppUsageFilter.WIFI   -> semanticColors.downloadColor
        AppUsageFilter.ALL    -> if (entry.mobileTotal > entry.wifiTotal) {
            semanticColors.uploadColor
        } else {
            semanticColors.downloadColor
        }
    }

    AppCard(
        onClick        = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier          = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconBox(
                packageName = entry.packageName,
                uid         = entry.uid,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically,
                ) {
                    Text(
                        text     = entry.appName,
                        style    = MaterialTheme.typography.titleSmall,
                        color    = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Text(
                        text  = ByteFormatter.formatBytes(displayBytes, useBinary = useBinaryUnits),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                val breakdown = when (filter) {
                    AppUsageFilter.ALL ->
                        "Mobile ${ByteFormatter.formatBytes(entry.mobileTotal, useBinaryUnits)} · Wi‑Fi ${ByteFormatter.formatBytes(entry.wifiTotal, useBinaryUnits)}"
                    AppUsageFilter.MOBILE ->
                        "↓ ${ByteFormatter.formatBytes(entry.mobileRx, useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(entry.mobileTx, useBinaryUnits)}"
                    AppUsageFilter.WIFI ->
                        "↓ ${ByteFormatter.formatBytes(entry.wifiRx, useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(entry.wifiTx, useBinaryUnits)}"
                }
                Text(
                    text     = breakdown,
                    style    = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconBox(
    packageName: String?,
    uid: Int,
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1         = packageName,
    ) {
        value = if (packageName == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager
                        .getApplicationIcon(packageName)
                        .toBitmap(width = 96, height = 96, config = Bitmap.Config.ARGB_8888)
                        .asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val loaded = iconBitmap
    if (loaded != null) {
        Image(
            bitmap             = loaded,
            contentDescription = null,
            modifier           = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Surface(
            modifier = Modifier.size(40.dp),
            shape    = RoundedCornerShape(10.dp),
            color    = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                val fallbackIcon = when {
                    uid < 0 -> Icons.Rounded.WifiTethering
                    uid < 10_000 -> Icons.Rounded.Settings
                    else -> Icons.Rounded.Android
                }
                Icon(
                    imageVector        = fallbackIcon,
                    contentDescription = null,
                    tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier           = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun AppUsageDetailDialog(
    entry: AppUsageEntry,
    useBinaryUnits: Boolean,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIconBox(packageName = entry.packageName, uid = entry.uid)
                Column {
                    Text(
                        text     = entry.appName,
                        style    = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text  = entry.packageName ?: "UID ${entry.uid}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailStatRow(
                    label = "Total",
                    value = ByteFormatter.formatBytes(entry.totalBytes, useBinaryUnits),
                    bold  = true,
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
                DetailStatRow(
                    label = "Mobile Total",
                    value = ByteFormatter.formatBytes(entry.mobileTotal, useBinaryUnits),
                )
                DetailStatRow(
                    label = "  Download / Upload",
                    value = "↓ ${ByteFormatter.formatBytes(entry.mobileRx, useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(entry.mobileTx, useBinaryUnits)}",
                    muted = true,
                )
                DetailStatRow(
                    label = "Wi‑Fi Total",
                    value = ByteFormatter.formatBytes(entry.wifiTotal, useBinaryUnits),
                )
                DetailStatRow(
                    label = "  Download / Upload",
                    value = "↓ ${ByteFormatter.formatBytes(entry.wifiRx, useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(entry.wifiTx, useBinaryUnits)}",
                    muted = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun DetailStatRow(
    label: String,
    value: String,
    bold: Boolean = false,
    muted: Boolean = false,
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.CenterVertically,
    ) {
        Text(
            text  = label,
            style = if (muted) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text  = value,
            style = (if (muted) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium).copy(
                fontFeatureSettings = "tnum",
                fontWeight          = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}
