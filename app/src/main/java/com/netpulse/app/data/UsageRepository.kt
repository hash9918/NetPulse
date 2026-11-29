package com.netpulse.app.data

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * Contract for all data-usage persistence operations.
 *
 * Dates are expressed as [LocalDate] values; the implementation converts them
 * to "yyyy-MM-dd" strings using the **device's default time zone** (via
 * [LocalDate.now] at the call site, or [java.time.ZoneId.systemDefault]
 * wherever the caller creates the [LocalDate]).
 *
 * [java.time.LocalDate] is available natively on minSdk 26 (Android 8.0)
 * without core library desugaring.
 */
interface UsageRepository {

    /**
     * Returns a [Flow] that emits the stored row for [date], or `null` if the
     * day has no recorded usage yet. Downstream collectors are notified on
     * every write to that row.
     */
    fun observeDay(date: LocalDate): Flow<DailyUsageEntity?>

    /**
     * Returns a [Flow] that emits all rows whose date falls in the given
     * calendar month, ordered chronologically.
     *
     * @param year  four-digit year, e.g. 2024
     * @param month 1-based month, e.g. 3 for March
     */
    fun observeMonth(year: Int, month: Int): Flow<List<DailyUsageEntity>>

    /** One-shot read of a single day's row; `null` when absent. */
    suspend fun getDay(date: LocalDate): DailyUsageEntity?

    /**
     * Atomically accumulates byte deltas into the row for [date].
     *
     * All delta values must be ≥ 0. The implementation will silently clamp
     * negative values to 0, but callers are expected to pass only the
     * difference (current counter − previous snapshot).
     */
    suspend fun addBytes(
        date: LocalDate,
        mobileRxDelta: Long,
        mobileTxDelta: Long,
        wifiRxDelta: Long,
        wifiTxDelta: Long,
    )
}
