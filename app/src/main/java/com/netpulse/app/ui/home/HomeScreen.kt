package com.netpulse.app.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.app.domain.SpeedSample
import com.netpulse.app.ui.components.AppCard
import com.netpulse.app.ui.components.SectionTitle
import com.netpulse.app.ui.components.StatTile
import com.netpulse.app.ui.theme.netPulseColors
import com.netpulse.app.util.ByteFormatter
import kotlin.math.max

/**
 * Live speed monitor dashboard + today's Mobile/Wi-Fi usage summary.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshStatus()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.setMonitoringEnabled(true)
    }

    val handleToggle: (Boolean) -> Unit = { enabled ->
        if (enabled &&
            !uiState.hasNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setMonitoringEnabled(enabled)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ── Header + Monitoring Toggle ────────────────────────────────────────
        MonitoringHeaderCard(
            isMonitoring              = uiState.isMonitoring,
            hasNotificationPermission = uiState.hasNotificationPermission,
            onToggle                  = handleToggle,
        )

        // ── Live Speed Readout + 60-second Canvas Graph ───────────────────────
        LiveSpeedCard(
            downBytesPerSec = uiState.downBytesPerSec,
            upBytesPerSec   = uiState.upBytesPerSec,
            speedHistory    = uiState.speedHistory,
            isMonitoring    = uiState.isMonitoring,
            useBits         = uiState.useBits,
        )

        // ── Today's Usage ─────────────────────────────────────────────────────
        SectionTitle(title = "Today's Usage")

        TodayTotalCard(
            totalBytes     = uiState.totalBytesToday,
            mobileBytes    = uiState.mobileTotalToday,
            wifiBytes      = uiState.wifiTotalToday,
            useBinaryUnits = uiState.useBinaryUnits,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                label       = "Mobile",
                value       = ByteFormatter.formatBytes(uiState.mobileTotalToday, uiState.useBinaryUnits),
                subtitle    = "↓ ${ByteFormatter.formatBytes(uiState.mobileRxToday, uiState.useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(uiState.mobileTxToday, uiState.useBinaryUnits)}",
                accentColor = MaterialTheme.netPulseColors.uploadColor,
                icon        = Icons.Rounded.CellTower,
                modifier    = Modifier.weight(1f),
            )
            StatTile(
                label       = "Wi\u2011Fi",
                value       = ByteFormatter.formatBytes(uiState.wifiTotalToday, uiState.useBinaryUnits),
                subtitle    = "↓ ${ByteFormatter.formatBytes(uiState.wifiRxToday, uiState.useBinaryUnits)} · ↑ ${ByteFormatter.formatBytes(uiState.wifiTxToday, uiState.useBinaryUnits)}",
                accentColor = MaterialTheme.netPulseColors.downloadColor,
                icon        = Icons.Rounded.Wifi,
                modifier    = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun MonitoringHeaderCard(
    isMonitoring: Boolean,
    hasNotificationPermission: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val downloadColor = MaterialTheme.netPulseColors.downloadColor
    val dotColor by animateColorAsState(
        targetValue   = if (isMonitoring) downloadColor else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(250),
        label         = "monitor_dot_color",
    )

    AppCard {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier              = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )

                Column {
                    Text(
                        text  = if (isMonitoring) "Monitoring Active" else "Monitoring Paused",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val subtitle = when {
                        isMonitoring && !hasNotificationPermission ->
                            "Notification permission off — status bar icon hidden"
                        isMonitoring ->
                            "Updating status bar & daily totals"
                        else ->
                            "Tap to start real-time speed monitor"
                    }
                    Text(
                        text  = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Switch(
                checked         = isMonitoring,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun LiveSpeedCard(
    downBytesPerSec: Double,
    upBytesPerSec: Double,
    speedHistory: List<SpeedSample>,
    isMonitoring: Boolean,
    useBits: Boolean,
) {
    val semanticColors = MaterialTheme.netPulseColors

    val animatedDown by animateFloatAsState(
        targetValue   = downBytesPerSec.toFloat(),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label         = "animated_download_speed",
    )
    val animatedUp by animateFloatAsState(
        targetValue   = upBytesPerSec.toFloat(),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label         = "animated_upload_speed",
    )

    val formattedDown = ByteFormatter.formatSpeed(
        bytesPerSec = if (animatedDown < 1f) 0.0 else animatedDown.toDouble(),
        useBits     = useBits,
    )
    val formattedUp = ByteFormatter.formatSpeed(
        bytesPerSec = if (animatedUp < 1f) 0.0 else animatedUp.toDouble(),
        useBits     = useBits,
    )

    AppCard {
        // ── Large animated Download & Upload readouts ─────────────────────────
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector        = Icons.Rounded.ArrowDownward,
                contentDescription = "Download",
                tint               = semanticColors.downloadColor,
                modifier           = Modifier.size(18.dp),
            )
            Text(
                text  = "DOWNLOAD",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text  = formattedDown,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector        = Icons.Rounded.ArrowUpward,
                    contentDescription = "Upload",
                    tint               = semanticColors.uploadColor,
                    modifier           = Modifier.size(16.dp),
                )
                Text(
                    text  = "Upload",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text  = formattedUp,
                style = MaterialTheme.typography.headlineSmall,
                color = semanticColors.uploadColor,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // ── 60-second Canvas Line Graph ───────────────────────────────────────
        SpeedLineGraph(
            samples       = speedHistory,
            downloadColor = semanticColors.downloadColor,
            uploadColor   = semanticColors.uploadColor,
            isMonitoring  = isMonitoring,
            useBits       = useBits,
        )
    }
}

@Composable
private fun SpeedLineGraph(
    samples: List<SpeedSample>,
    downloadColor: Color,
    uploadColor: Color,
    isMonitoring: Boolean,
    useBits: Boolean,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val downPath = remember { Path() }
    val downFillPath = remember { Path() }
    val upPath = remember { Path() }

    // Minimum 10 KB/s ceiling so tiny background noise does not fill the graph height.
    val peakBytesPerSec = remember(samples) {
        val rawMax = samples.maxOfOrNull { max(it.downBytesPerSec, it.upBytesPerSec) } ?: 0.0
        max(rawMax, 10_000.0)
    }

    Column {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Text(
                text  = if (isMonitoring) "Last 60 seconds" else "60-second history",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text  = "Scale: ${ByteFormatter.formatSpeed(peakBytesPerSec, useBits = useBits)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f || samples.size < 2) return@Canvas

            val topPadding    = 6.dp.toPx()
            val bottomPadding = 4.dp.toPx()
            val plotHeight    = (h - topPadding - bottomPadding).coerceAtLeast(1f)

            // Subtle horizontal reference lines (top, mid, baseline)
            val gridSteps = 2
            for (i in 0..gridSteps) {
                val y = topPadding + plotHeight * (i.toFloat() / gridSteps)
                drawLine(
                    color       = gridColor,
                    start       = Offset(0f, y),
                    end         = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            fun yFor(bytesPerSec: Double): Float {
                val ratio = (bytesPerSec / peakBytesPerSec).coerceIn(0.0, 1.0).toFloat()
                return topPadding + plotHeight * (1f - ratio)
            }

            val stepX = w / (samples.size - 1).toFloat()

            // Reuse pre-allocated Path instances to avoid per-frame allocations
            downPath.reset()
            downFillPath.reset()
            upPath.reset()

            samples.forEachIndexed { index, sample ->
                val x = index * stepX
                val downY = yFor(sample.downBytesPerSec)
                val upY   = yFor(sample.upBytesPerSec)

                if (index == 0) {
                    downPath.moveTo(x, downY)
                    downFillPath.moveTo(x, topPadding + plotHeight)
                    downFillPath.lineTo(x, downY)
                    upPath.moveTo(x, upY)
                } else {
                    val prevX = (index - 1) * stepX
                    val midX  = (prevX + x) / 2f
                    val prevDownY = yFor(samples[index - 1].downBytesPerSec)
                    val prevUpY   = yFor(samples[index - 1].upBytesPerSec)

                    downPath.cubicTo(midX, prevDownY, midX, downY, x, downY)
                    downFillPath.cubicTo(midX, prevDownY, midX, downY, x, downY)
                    upPath.cubicTo(midX, prevUpY, midX, upY, x, upY)
                }
            }

            downFillPath.lineTo(w, topPadding + plotHeight)
            downFillPath.close()

            drawPath(
                path  = downFillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        downloadColor.copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    startY = topPadding,
                    endY   = topPadding + plotHeight,
                ),
            )

            drawPath(
                path  = upPath,
                color = uploadColor.copy(alpha = 0.85f),
                style = Stroke(
                    width = 1.75.dp.toPx(),
                    cap   = StrokeCap.Round,
                    join  = StrokeJoin.Round,
                ),
            )

            drawPath(
                path  = downPath,
                color = downloadColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap   = StrokeCap.Round,
                    join  = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun TodayTotalCard(
    totalBytes: Long,
    mobileBytes: Long,
    wifiBytes: Long,
    useBinaryUnits: Boolean,
) {
    val semanticColors = MaterialTheme.netPulseColors
    val wifiFraction = if (totalBytes > 0L) {
        (wifiBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val mobileFraction = if (totalBytes > 0L) {
        (mobileBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    AppCard {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.Bottom,
        ) {
            Column {
                Text(
                    text  = "Total Today",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text  = ByteFormatter.formatBytes(totalBytes, useBinary = useBinaryUnits),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (totalBytes > 0L) {
                val wifiPct = (wifiFraction * 100).toInt()
                Text(
                    text  = "$wifiPct% Wi\u2011Fi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Calm proportional bar: Wi-Fi (teal) + Mobile (violet)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (totalBytes > 0L) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (wifiFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(wifiFraction)
                                .fillMaxHeight()
                                .background(semanticColors.downloadColor),
                        )
                    }
                    if (mobileFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(mobileFraction)
                                .fillMaxHeight()
                                .background(semanticColors.uploadColor),
                        )
                    }
                }
            }
        }
    }
}
