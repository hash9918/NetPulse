package com.netpulse.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-JVM unit tests for [SpeedCalculator].
 * No Android dependencies — runs with `./gradlew :app:test`.
 */
class SpeedCalculatorTest {

    private val DELTA = 0.001  // acceptable floating-point tolerance

    // ── Normal cases ──────────────────────────────────────────────────────────

    @Test
    fun calculate_returnsCorrectDown_forNormalCase() {
        val s = SpeedCalculator.calculate(0L, 0L, 1_000L, 500L, 1_000L)
        assertEquals("downBytesPerSec", 1_000.0, s.downBytesPerSec, DELTA)
        assertEquals("upBytesPerSec",     500.0, s.upBytesPerSec,   DELTA)
    }

    @Test
    fun calculate_handlesSubSecondElapsed() {
        // 500 B in 500 ms = 1 000 B/s
        val s = SpeedCalculator.calculate(0L, 0L, 500L, 0L, 500L)
        assertEquals(1_000.0, s.downBytesPerSec, DELTA)
    }

    @Test
    fun calculate_handlesMultiSecondElapsed() {
        // 6 000 B in 2 000 ms = 3 000 B/s
        val s = SpeedCalculator.calculate(0L, 0L, 6_000L, 0L, 2_000L)
        assertEquals(3_000.0, s.downBytesPerSec, DELTA)
    }

    @Test
    fun calculate_returnsZeroSpeed_whenNoTraffic() {
        // Both counters unchanged → 0 B/s
        val s = SpeedCalculator.calculate(500L, 200L, 500L, 200L, 1_000L)
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_handlesLargeCounters() {
        // 1 GiB transferred in 1 s
        val oneGiB = 1L shl 30  // 1 073 741 824
        val s = SpeedCalculator.calculate(0L, 0L, oneGiB, 0L, 1_000L)
        assertEquals(oneGiB.toDouble(), s.downBytesPerSec, 1.0)
    }

    @Test
    fun calculate_handlesNonZeroBaseline() {
        // Previous counters are large; only the delta matters
        val s = SpeedCalculator.calculate(
            previousRxBytes = 1_000_000_000L,
            previousTxBytes = 500_000_000L,
            currentRxBytes  = 1_000_002_000L,
            currentTxBytes  = 500_001_000L,
            elapsedMillis   = 1_000L,
        )
        assertEquals(2_000.0, s.downBytesPerSec, DELTA)
        assertEquals(1_000.0, s.upBytesPerSec,   DELTA)
    }

    // ── Counter reset / edge cases ────────────────────────────────────────────

    @Test
    fun calculate_returnsZero_whenRxCounterResets() {
        // current rx < previous rx → counter was reset (e.g. reboot)
        val s = SpeedCalculator.calculate(
            previousRxBytes = 1_000L,
            previousTxBytes = 0L,
            currentRxBytes  = 50L,    // decreased
            currentTxBytes  = 100L,
            elapsedMillis   = 1_000L,
        )
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_returnsZero_whenTxCounterResets() {
        val s = SpeedCalculator.calculate(
            previousRxBytes = 0L,
            previousTxBytes = 1_000L,
            currentRxBytes  = 100L,
            currentTxBytes  = 50L,    // decreased
            elapsedMillis   = 1_000L,
        )
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_returnsZero_whenBothCountersReset() {
        val s = SpeedCalculator.calculate(5_000L, 3_000L, 0L, 0L, 1_000L)
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_returnsZero_whenElapsedIsZero() {
        // Avoid division by zero
        val s = SpeedCalculator.calculate(0L, 0L, 1_000L, 500L, 0L)
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_returnsZero_whenElapsedIsNegative() {
        val s = SpeedCalculator.calculate(0L, 0L, 1_000L, 500L, -500L)
        assertEquals(SpeedSample.ZERO, s)
    }

    @Test
    fun calculate_returnsZero_whenPreviousIsMaxLong() {
        // Long.MAX_VALUE - Long.MAX_VALUE = 0, but current > previous would overflow to negative
        val s = SpeedCalculator.calculate(
            previousRxBytes = Long.MAX_VALUE,
            previousTxBytes = 0L,
            currentRxBytes  = 0L,          // counter reset to 0
            currentTxBytes  = 0L,
            elapsedMillis   = 1_000L,
        )
        assertEquals(SpeedSample.ZERO, s)
    }
}
