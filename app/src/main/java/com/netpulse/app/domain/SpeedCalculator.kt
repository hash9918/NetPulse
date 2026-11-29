package com.netpulse.app.domain

/**
 * Pure function that converts two pairs of absolute cumulative byte counters
 * into a [SpeedSample] (bytes/second).
 *
 * This object is stateless. The [CounterDeltaTracker] is the stateful
 * companion that persists counters between calls.
 */
object SpeedCalculator {

    /**
     * Calculates download/upload speed from two successive counter snapshots.
     *
     * @param previousRxBytes Rx counter at the start of the interval.
     * @param previousTxBytes Tx counter at the start of the interval.
     * @param currentRxBytes  Rx counter at the end of the interval.
     * @param currentTxBytes  Tx counter at the end of the interval.
     * @param elapsedMillis   Wall-clock milliseconds between the two snapshots.
     *                        Must be > 0; ≤ 0 returns [SpeedSample.ZERO].
     *
     * @return [SpeedSample.ZERO] when:
     *   - [elapsedMillis] ≤ 0 (invalid interval — avoids division by zero)
     *   - either counter decreased (device rebooted / TrafficStats reset)
     *   - no bytes were transferred (deltas both zero → speeds are literally 0.0)
     */
    fun calculate(
        previousRxBytes: Long,
        previousTxBytes: Long,
        currentRxBytes: Long,
        currentTxBytes: Long,
        elapsedMillis: Long,
    ): SpeedSample {
        if (elapsedMillis <= 0L) return SpeedSample.ZERO

        val rxDelta = currentRxBytes - previousRxBytes
        val txDelta = currentTxBytes - previousTxBytes

        // Negative delta means the counter was reset (reboot or OS counter wrap).
        // Return ZERO for this sample rather than a meaningless negative or
        // astronomically large value.
        if (rxDelta < 0L || txDelta < 0L) return SpeedSample.ZERO

        val elapsedSec = elapsedMillis / 1_000.0
        return SpeedSample(
            downBytesPerSec = rxDelta / elapsedSec,
            upBytesPerSec   = txDelta / elapsedSec,
        )
    }
}
