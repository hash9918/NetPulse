package com.netpulse.app.domain

/**
 * Stateful tracker that converts absolute cumulative network byte counters
 * (as returned by `android.net.TrafficStats`) into per-interval deltas.
 *
 * **Counter reset handling:** When the new reading is less than the stored
 * baseline (device rebooted, OS counter wrap, or the monitoring UID changed),
 * the tracker re-baselines silently and returns `Delta(0, 0)` for that interval
 * — no double-counting, no data loss on the next call.
 *
 * This class is **not thread-safe**. Callers must synchronise externally
 * or confine usage to a single coroutine/thread (e.g., a `Dispatchers.IO`
 * coroutine in `SpeedMonitorService`).
 *
 * ### Typical usage
 * ```kotlin
 * val tracker = CounterDeltaTracker()
 *
 * // Called periodically (e.g. every 1 s):
 * val delta = tracker.update(TrafficStats.getTotalRxBytes(), TrafficStats.getTotalTxBytes())
 * // delta.rxBytes / delta.txBytes are safe, non-negative values to pass to
 * // SpeedCalculator and UsageRepository.addBytes.
 * ```
 */
class CounterDeltaTracker {

    /**
     * Non-negative byte delta for one measurement interval.
     * Both fields are guaranteed to be ≥ 0.
     */
    data class Delta(
        val rxBytes: Long,
        val txBytes: Long,
    )

    private var lastRxBytes: Long? = null
    private var lastTxBytes: Long? = null

    /**
     * Feed the latest absolute cumulative counters and receive the delta
     * since the previous call.
     *
     * - **First call:** stores the baseline, returns `Delta(0, 0)`.
     * - **Subsequent calls:** returns non-negative deltas.
     * - **Counter reset detected** (`current < previous`): re-baselines to
     *   the new values and returns `Delta(0, 0)` for this interval.
     *
     * @param currentRxBytes Latest Rx counter from TrafficStats (or equivalent).
     *   Pass `0L` rather than `TrafficStats.UNSUPPORTED` (-1L) when the stats
     *   are unavailable; the service layer is responsible for that mapping.
     * @param currentTxBytes Latest Tx counter. Same guidance applies.
     */
    fun update(currentRxBytes: Long, currentTxBytes: Long): Delta {
        val prevRx = lastRxBytes
        val prevTx = lastTxBytes

        // Always update the baseline first so the *next* call is correct even
        // if we return 0 for this one.
        lastRxBytes = currentRxBytes
        lastTxBytes = currentTxBytes

        if (prevRx == null || prevTx == null) {
            // First observation: no interval to measure yet.
            return Delta(0L, 0L)
        }

        val rxDelta = currentRxBytes - prevRx
        val txDelta = currentTxBytes - prevTx

        return if (rxDelta < 0L || txDelta < 0L) {
            // Counter reset (e.g. device rebooted between samples).
            // The baseline has already been updated above; next call is clean.
            Delta(0L, 0L)
        } else {
            Delta(rxBytes = rxDelta, txBytes = txDelta)
        }
    }

    /**
     * Clears the stored baseline so the next [update] call behaves as the
     * very first call. Call this when the monitoring service stops and
     * is about to restart to prevent a stale baseline producing a huge delta.
     */
    fun reset() {
        lastRxBytes = null
        lastTxBytes = null
    }

    /**
     * `true` before the first [update] call and after each [reset].
     * Useful for the service to decide whether a "first-run" notification
     * should be suppressed.
     */
    val isUninitialized: Boolean
        get() = lastRxBytes == null
}
