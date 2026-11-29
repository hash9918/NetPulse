package com.netpulse.app.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.netpulse.app.ui.usage.DailyUsageRow
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports a month's daily usage rows as a CSV file inside `context.cacheDir/exports/`
 * and returns a `FileProvider` [Uri] ready for the Android share sheet.
 */
@Singleton
class CsvExporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Writes CSV data for [month] into `cacheDir/exports/` and returns its
     * content [Uri] via [FileProvider].
     */
    suspend fun exportMonth(
        month: YearMonth,
        rows: List<DailyUsageRow>,
        useBinaryUnits: Boolean,
    ): Uri = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, EXPORTS_SUBDIR).apply { mkdirs() }
        val file = File(exportDir, "netpulse-usage-$month.csv")

        val totalMobile = rows.sumOf { it.mobileBytes }
        val totalWifi   = rows.sumOf { it.wifiBytes }
        val grandTotal  = totalMobile + totalWifi

        val csv = buildString {
            appendLine("Date,Mobile (Bytes),Mobile,Wi-Fi (Bytes),Wi-Fi,Total (Bytes),Total")
            rows.forEach { row ->
                appendLine(
                    listOf(
                        escapeCsv(row.date),
                        row.mobileBytes.toString(),
                        escapeCsv(ByteFormatter.formatBytes(row.mobileBytes, useBinaryUnits)),
                        row.wifiBytes.toString(),
                        escapeCsv(ByteFormatter.formatBytes(row.wifiBytes, useBinaryUnits)),
                        row.totalBytes.toString(),
                        escapeCsv(ByteFormatter.formatBytes(row.totalBytes, useBinaryUnits)),
                    ).joinToString(",")
                )
            }
            appendLine(
                listOf(
                    "Total",
                    totalMobile.toString(),
                    escapeCsv(ByteFormatter.formatBytes(totalMobile, useBinaryUnits)),
                    totalWifi.toString(),
                    escapeCsv(ByteFormatter.formatBytes(totalWifi, useBinaryUnits)),
                    grandTotal.toString(),
                    escapeCsv(ByteFormatter.formatBytes(grandTotal, useBinaryUnits)),
                ).joinToString(",")
            )
        }

        file.writeText(csv, Charsets.UTF_8)

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    /**
     * Builds a chooser [Intent] for sharing the exported CSV [uri].
     */
    fun buildShareIntent(month: YearMonth, uri: Uri): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "NetPulse Usage - $month")
            clipData = ClipData.newUri(context.contentResolver, "NetPulse Usage CSV", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Export $month Usage CSV")
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private companion object {
        const val EXPORTS_SUBDIR = "exports"
    }
}
