package com.netpulse.app.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for [DailyUsageEntity].
 *
 * Declared as an abstract class (not an interface) so that [addBytes]
 * can be a concrete `open suspend fun` annotated with @Transaction —
 * this is the most reliable way to call other DAO suspending methods
 * inside a single database transaction.
 */
@Dao
abstract class DailyUsageDao {

    // ── Write ─────────────────────────────────────────────────────────────────

    /**
     * Insert or replace a row. Uses Room's @Upsert (available since Room 2.5).
     * Callers should prefer [addBytes] to prevent overwriting accumulated totals.
     */
    @Upsert
    abstract suspend fun upsert(entity: DailyUsageEntity)

    // ── Reactive reads ────────────────────────────────────────────────────────

    /**
     * Observe a single day. Emits `null` when no data exists yet for [date].
     * [date] must be "yyyy-MM-dd".
     */
    @Query("SELECT * FROM daily_usage WHERE date = :date")
    abstract fun observeDay(date: String): Flow<DailyUsageEntity?>

    /**
     * Observe all rows with dates in the closed interval [startDate, endDate],
     * ordered chronologically. Lexicographic ordering is equivalent to
     * chronological ordering for ISO-8601 "yyyy-MM-dd" strings.
     */
    @Query(
        """
        SELECT * FROM daily_usage
        WHERE  date BETWEEN :startDate AND :endDate
        ORDER  BY date ASC
        """
    )
    abstract fun observeMonth(startDate: String, endDate: String): Flow<List<DailyUsageEntity>>

    // ── One-shot reads ────────────────────────────────────────────────────────

    /** Suspend read of a single day. Returns `null` when absent. */
    @Query("SELECT * FROM daily_usage WHERE date = :date")
    abstract suspend fun getDay(date: String): DailyUsageEntity?

    // ── Delta accumulation ────────────────────────────────────────────────────

    /**
     * Atomically add byte deltas to the row for [date].
     *
     * - If no row exists yet, inserts one with the delta values as the initial
     *   totals (correct: the device was on for <1 day since last reboot).
     * - If a row already exists, adds each delta to the stored total.
     *
     * **Never call [upsert] directly with raw TrafficStats counter values.**
     * TrafficStats counters reset on reboot; only deltas (counter[now] −
     * counter[lastSnapshot]) must be passed here.
     *
     * Wrapped in @Transaction so the read + conditional write is atomic.
     */
    @Transaction
    open suspend fun addBytes(
        date: String,
        mobileRxDelta: Long,
        mobileTxDelta: Long,
        wifiRxDelta: Long,
        wifiTxDelta: Long,
    ) {
        // Guard: silently discard negative deltas (e.g. counter reset on reboot
        // that the caller failed to detect). The service layer is responsible
        // for detecting resets before calling here, but this is a safety net.
        val safeMobileRx = mobileRxDelta.coerceAtLeast(0L)
        val safeMobileTx = mobileTxDelta.coerceAtLeast(0L)
        val safeWifiRx   = wifiRxDelta.coerceAtLeast(0L)
        val safeWifiTx   = wifiTxDelta.coerceAtLeast(0L)

        val existing = getDay(date)
        if (existing == null) {
            upsert(
                DailyUsageEntity(
                    date     = date,
                    mobileRx = safeMobileRx,
                    mobileTx = safeMobileTx,
                    wifiRx   = safeWifiRx,
                    wifiTx   = safeWifiTx,
                )
            )
        } else {
            upsert(
                existing.copy(
                    mobileRx = existing.mobileRx + safeMobileRx,
                    mobileTx = existing.mobileTx + safeMobileTx,
                    wifiRx   = existing.wifiRx   + safeWifiRx,
                    wifiTx   = existing.wifiTx   + safeWifiTx,
                )
            )
        }
    }
}
