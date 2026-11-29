package com.netpulse.app.ui.usage

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.app.data.AppUsageEntry
import com.netpulse.app.ui.components.AppCard
import com.netpulse.app.ui.theme.netPulseColors
import com.netpulse.app.util.ByteFormatter
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

/**
 * Monthly Mobile & Wi-Fi data usage screen with a month switcher, daily Canvas
 * stacked bar chart, and spreadsheet-style day-by-day table.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UsageScreen(
    modifier: Modifier = Modifier,
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    var inspectedApp by remember { mutableStateOf<AppUsageEntry?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (uiState.activeTab == UsageViewTab.BY_APP) {
            viewModel.refreshAppUsage()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.shareEvents.collect { shareIntent ->
            runCatching { context.startActivity(shareIntent) }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonth = uiState.selectedMonth,
            onDismiss    = { showMonthPicker = false },
            onConfirm    = { picked ->
                viewModel.selectMonth(picked)
                showMonthPicker = false
            },
        )
    }

    inspectedApp?.let { app ->
        AppUsageDetailDialog(
            entry          = app,
            useBinaryUnits = uiState.useBinaryUnits,
            onDismiss      = { inspectedApp = null },
        )
    }

    LazyColumn(
        modifier        = modifier.fillMaxSize(),
        contentPadding  = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // ── Screen header + tab switcher ──────────────────────────────────────
        item(key = "header") {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                Text(
                    text  = "Usage",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                if (uiState.activeTab == UsageViewTab.DAILY) {
                    FilledTonalButton(
                        onClick        = viewModel::exportSelectedMonth,
                        enabled        = !uiState.isLoading && !uiState.isExporting && uiState.days.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector        = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier           = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text  = if (uiState.isExporting) "Exporting…" else "Export",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    IconButton(
                        onClick = viewModel::refreshAppUsage,
                        enabled = !uiState.isAppUsageLoading,
                    ) {
                        Icon(
                            imageVector        = Icons.Rounded.Refresh,
                            contentDescription = "Refresh app usage",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            UsageTabSwitcher(
                activeTab   = uiState.activeTab,
                onSelectTab = viewModel::selectTab,
            )

            Spacer(modifier = Modifier.height(14.dp))
        }

        if (uiState.activeTab == UsageViewTab.DAILY) {
            // ── Month switcher ────────────────────────────────────────────────
            item(key = "month_switcher") {
                MonthSwitcherCard(
                    selectedMonth = uiState.selectedMonth,
                    canGoNext     = uiState.canGoNext,
                    onPrevious    = viewModel::previousMonth,
                    onNext        = viewModel::nextMonth,
                    onPickMonth   = { showMonthPicker = true },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // ── Daily bar chart ───────────────────────────────────────────────
            item(key = "bar_chart") {
                MonthlyBarChartCard(
                    uiState = uiState,
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            // ── Sticky spreadsheet header ─────────────────────────────────────
            stickyHeader(key = "table_header") {
                TableHeaderRow()
            }

            // ── Day rows (every calendar day of the month) ────────────────────
            itemsIndexed(
                items = uiState.days,
                key   = { _, row -> row.date },
            ) { index, row ->
                TableDayRow(
                    row            = row,
                    isZebra        = index % 2 == 1,
                    useBinaryUnits = uiState.useBinaryUnits,
                )
            }

            // ── Footer row with monthly totals ────────────────────────────────
            item(key = "table_footer") {
                TableFooterRow(
                    mobileTotal    = uiState.monthlyMobileTotal,
                    wifiTotal      = uiState.monthlyWifiTotal,
                    grandTotal     = uiState.monthlyGrandTotal,
                    useBinaryUnits = uiState.useBinaryUnits,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            // ── Per-App period & filter controls ──────────────────────────────
            item(key = "app_controls") {
                AppUsageControlsCard(
                    selectedPeriod = uiState.appUsagePeriod,
                    selectedFilter = uiState.appUsageFilter,
                    onSelectPeriod = viewModel::selectAppPeriod,
                    onSelectFilter = viewModel::selectAppFilter,
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            when {
                !uiState.hasAppUsagePermission -> {
                    item(key = "app_permission") {
                        AppUsagePermissionCard(
                            onGrantClick = {
                                runCatching {
                                    context.startActivity(viewModel.buildUsageAccessSettingsIntent())
                                }
                            },
                        )
                    }
                }
                uiState.isAppUsageLoading -> {
                    item(key = "app_loading") {
                        AppUsageLoadingCard()
                    }
                }
                uiState.appEntries.isEmpty() -> {
                    item(key = "app_empty") {
                        AppUsageEmptyCard(period = uiState.appUsagePeriod)
                    }
                }
                else -> {
                    item(key = "app_summary") {
                        AppUsageSummaryCard(
                            period         = uiState.appUsagePeriod,
                            filter         = uiState.appUsageFilter,
                            appCount       = uiState.appEntries.size,
                            totalBytes     = uiState.appTotalBytes,
                            useBinaryUnits = uiState.useBinaryUnits,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    val topApp = uiState.appEntries.first()
                    val maxBytes = when (uiState.appUsageFilter) {
                        AppUsageFilter.ALL    -> topApp.totalBytes
                        AppUsageFilter.MOBILE -> topApp.mobileTotal
                        AppUsageFilter.WIFI   -> topApp.wifiTotal
                    }

                    items(
                        items = uiState.appEntries,
                        key   = { "app_${it.uid}" },
                    ) { entry ->
                        AppUsageRowCard(
                            entry          = entry,
                            filter         = uiState.appUsageFilter,
                            maxBytesInList = maxBytes,
                            useBinaryUnits = uiState.useBinaryUnits,
                            onClick        = { inspectedApp = entry },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// Month Switcher
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun MonthSwitcherCard(
    selectedMonth: YearMonth,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPickMonth: () -> Unit,
) {
    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    }

    AppCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector        = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous month",
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickMonth),
            ) {
                Row(
                    modifier              = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AnimatedContent(
                        targetState    = selectedMonth,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label          = "month_title",
                    ) { month ->
                        Text(
                            text  = month.format(monthFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Icon(
                        imageVector        = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Pick month and year",
                        tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier           = Modifier.size(18.dp),
                    )
                }
            }

            IconButton(
                onClick = onNext,
                enabled = canGoNext,
            ) {
                Icon(
                    imageVector        = Icons.Rounded.ChevronRight,
                    contentDescription = "Next month",
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// Daily Totals Bar Chart (Compose Canvas)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun MonthlyBarChartCard(
    uiState: UsageUiState,
) {
    val semanticColors = MaterialTheme.netPulseColors
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val todayHighlightColor = MaterialTheme.colorScheme.primary

    val peakBytes = remember(uiState.days) {
        val rawMax = uiState.days.maxOfOrNull { it.totalBytes } ?: 0L
        max(rawMax, 1_024L)
    }

    // Smooth bar reveal whenever month or totals change
    val barProgress by animateFloatAsState(
        targetValue   = if (uiState.isLoading) 0f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label         = "bar_chart_reveal",
    )

    AppCard {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.Top,
        ) {
            Column {
                Text(
                    text  = "Monthly Total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text  = ByteFormatter.formatBytes(
                        bytes     = uiState.monthlyGrandTotal,
                        useBinary = uiState.useBinaryUnits,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendChip(label = "Wi\u2011Fi", color = semanticColors.downloadColor)
                LegendChip(label = "Mobile", color = semanticColors.uploadColor)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (uiState.isEmpty) {
            Box(
                modifier         = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text  = "No usage recorded for this month yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val days = uiState.days
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text  = "Peak: ${ByteFormatter.formatBytes(peakBytes, uiState.useBinaryUnits)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp),
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f || days.isEmpty()) return@Canvas

                val topPad = 4.dp.toPx()
                val plotH = (h - topPad).coerceAtLeast(1f)

                // Faint horizontal guide lines
                for (i in 0..2) {
                    val y = topPad + plotH * (i / 2f)
                    drawLine(
                        color       = gridColor,
                        start       = Offset(0f, y),
                        end         = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val count = days.size
                val slotW = w / count.toFloat()
                val barW = (slotW * 0.62f).coerceAtLeast(2.dp.toPx())
                val radius = CornerRadius(barW / 2f, barW / 2f)

                days.forEachIndexed { idx, row ->
                    val left = idx * slotW + (slotW - barW) / 2f

                    if (row.isToday) {
                        drawRoundRect(
                            color        = todayHighlightColor.copy(alpha = 0.12f),
                            topLeft      = Offset(left - 1.dp.toPx(), topPad),
                            size         = Size(barW + 2.dp.toPx(), plotH),
                            cornerRadius = radius,
                        )
                    }

                    val totalHeight = ((row.totalBytes.toDouble() / peakBytes.toDouble())
                        .coerceIn(0.0, 1.0)
                        .toFloat()) * plotH * barProgress

                    if (totalHeight <= 0f) return@forEachIndexed

                    val wifiHeight = if (row.totalBytes > 0L) {
                        totalHeight * (row.wifiBytes.toFloat() / row.totalBytes.toFloat())
                    } else {
                        0f
                    }
                    val mobileHeight = (totalHeight - wifiHeight).coerceAtLeast(0f)

                    // Draw Wi-Fi at bottom, Mobile stacked above
                    if (wifiHeight > 0f) {
                        drawRoundRect(
                            color        = semanticColors.downloadColor,
                            topLeft      = Offset(left, h - wifiHeight),
                            size         = Size(barW, wifiHeight),
                            cornerRadius = if (mobileHeight <= 0f) radius else CornerRadius.Zero,
                        )
                    }
                    if (mobileHeight > 0f) {
                        drawRoundRect(
                            color        = semanticColors.uploadColor,
                            topLeft      = Offset(left, h - totalHeight),
                            size         = Size(barW, mobileHeight),
                            cornerRadius = radius,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val lastDay = days.size
                listOf(1, 10, 20, lastDay).forEach { labelDay ->
                    Text(
                        text  = labelDay.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendChip(
    label: String,
    color: Color,
) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text  = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// Spreadsheet Table (Sticky Header + Zebra Rows + Today Highlight + Footer)
// ═════════════════════════════════════════════════════════════════════════════

private const val COL_DATE_WEIGHT = 1.05f
private const val COL_NUM_WEIGHT  = 1f
private const val COL_TOT_WEIGHT  = 1.05f

@Composable
private fun TableHeaderRow() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column {
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderCell("Date",   Modifier.weight(COL_DATE_WEIGHT), TextAlign.Start)
                HeaderCell("Mobile", Modifier.weight(COL_NUM_WEIGHT),  TextAlign.End)
                HeaderCell("Wi\u2011Fi", Modifier.weight(COL_NUM_WEIGHT), TextAlign.End)
                HeaderCell("Total",  Modifier.weight(COL_TOT_WEIGHT),  TextAlign.End)
            }
            HorizontalDivider(
                thickness = 0.75.dp,
                color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    modifier: Modifier,
    align: TextAlign,
) {
    Text(
        text      = text,
        modifier  = modifier,
        textAlign = align,
        style     = MaterialTheme.typography.labelMedium,
        color     = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines  = 1,
        overflow  = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TableDayRow(
    row: DailyUsageRow,
    isZebra: Boolean,
    useBinaryUnits: Boolean,
) {
    val bgColor = when {
        row.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        isZebra     -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
        else        -> MaterialTheme.colorScheme.surface
    }

    val dateColor = if (row.isToday) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val isZeroRow = row.totalBytes == 0L
    val valueColor = if (isZeroRow && !row.isToday) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(modifier = Modifier.background(bgColor)) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text       = if (row.isToday) "${row.dayLabel} •" else row.dayLabel,
                modifier   = Modifier.weight(COL_DATE_WEIGHT),
                style      = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight          = if (row.isToday) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color      = dateColor,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
            )
            NumericCell(
                bytes          = row.mobileBytes,
                useBinaryUnits = useBinaryUnits,
                color          = valueColor,
                bold           = false,
                modifier       = Modifier.weight(COL_NUM_WEIGHT),
            )
            NumericCell(
                bytes          = row.wifiBytes,
                useBinaryUnits = useBinaryUnits,
                color          = valueColor,
                bold           = false,
                modifier       = Modifier.weight(COL_NUM_WEIGHT),
            )
            NumericCell(
                bytes          = row.totalBytes,
                useBinaryUnits = useBinaryUnits,
                color          = if (row.isToday) MaterialTheme.colorScheme.onSurface else valueColor,
                bold           = row.totalBytes > 0L,
                modifier       = Modifier.weight(COL_TOT_WEIGHT),
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
        )
    }
}

@Composable
private fun TableFooterRow(
    mobileTotal: Long,
    wifiTotal: Long,
    grandTotal: Long,
    useBinaryUnits: Boolean,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
    ) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text     = "Total",
                modifier = Modifier.weight(COL_DATE_WEIGHT),
                style    = MaterialTheme.typography.labelLarge,
                color    = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            NumericCell(
                bytes          = mobileTotal,
                useBinaryUnits = useBinaryUnits,
                color          = MaterialTheme.colorScheme.onSurface,
                bold           = true,
                modifier       = Modifier.weight(COL_NUM_WEIGHT),
            )
            NumericCell(
                bytes          = wifiTotal,
                useBinaryUnits = useBinaryUnits,
                color          = MaterialTheme.colorScheme.onSurface,
                bold           = true,
                modifier       = Modifier.weight(COL_NUM_WEIGHT),
            )
            NumericCell(
                bytes          = grandTotal,
                useBinaryUnits = useBinaryUnits,
                color          = MaterialTheme.colorScheme.primary,
                bold           = true,
                modifier       = Modifier.weight(COL_TOT_WEIGHT),
            )
        }
    }
}

@Composable
private fun NumericCell(
    bytes: Long,
    useBinaryUnits: Boolean,
    color: Color,
    bold: Boolean,
    modifier: Modifier = Modifier,
) {
    Text(
        text      = ByteFormatter.formatBytes(bytes, useBinary = useBinaryUnits),
        modifier  = modifier,
        textAlign = TextAlign.End,
        style     = MaterialTheme.typography.bodySmall.copy(
            fontFeatureSettings = "tnum",
            fontWeight          = if (bold) FontWeight.Medium else FontWeight.Normal,
        ),
        color     = color,
        maxLines  = 1,
        overflow  = TextOverflow.Ellipsis,
    )
}

// ═════════════════════════════════════════════════════════════════════════════
// Month & Year Picker Dialog
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onConfirm: (YearMonth) -> Unit,
) {
    val currentMonth = remember { YearMonth.now() }
    var pickedYear by rememberSaveable { mutableIntStateOf(initialMonth.year) }
    val locale = Locale.getDefault()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { pickedYear-- }) {
                    Icon(
                        imageVector        = Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous year",
                    )
                }
                Text(
                    text  = pickedYear.toString(),
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(
                    onClick = { pickedYear++ },
                    enabled = pickedYear < currentMonth.year,
                ) {
                    Icon(
                        imageVector        = Icons.Rounded.ChevronRight,
                        contentDescription = "Next year",
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val months = Month.entries.chunked(3)
                months.forEach { rowMonths ->
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowMonths.forEach { month ->
                            val candidate = YearMonth.of(pickedYear, month)
                            val enabled = !candidate.isAfter(currentMonth)
                            val selected = candidate == initialMonth

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = enabled) { onConfirm(candidate) },
                                shape    = RoundedCornerShape(12.dp),
                                color    = when {
                                    selected -> MaterialTheme.colorScheme.primaryContainer
                                    else     -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border   = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                            ) {
                                Box(
                                    modifier         = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text  = month.getDisplayName(TextStyle.SHORT, locale),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else     -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
