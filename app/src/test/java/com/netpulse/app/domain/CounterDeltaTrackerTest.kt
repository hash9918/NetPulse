package com.netpulse.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM unit tests for [CounterDeltaTracker].
 */
class CounterDeltaTrackerTest {

    private lateinit var tracker: CounterDeltaTracker

    @Before
    fun setUp() { tracker = CounterDeltaTracker() }

    // ── First-call semantics ──────────────────────────────────────────────────

    @Test
    fun update_returnsZeroDelta_onFirstCall() {
        val d = tracker.update(1_000L, 500L)
        assertEquals("rxBytes on first call", 0L, d.rxBytes)
        assertEquals("txBytes on first call", 0L, d.txBytes)
    }

    @Test
    fun update_baselinesCorrectly_forSecondCall() {
        tracker.update(1_000L, 500L)              // baseline
        val d = tracker.update(1_600L, 700L)      // +600 rx, +200 tx
        assertEquals(600L, d.rxBytes)
        assertEquals(200L, d.txBytes)
    }

    // ── Normal accumulation ───────────────────────────────────────────────────

    @Test
    fun update_returnsCorrectDelta_overMultipleCalls() {
        tracker.update(0L, 0L)
        tracker.update(100L, 50L)                 // delta = 100, 50
        tracker.update(300L, 150L)                // delta = 200, 100
        val d = tracker.update(600L, 300L)        // delta = 300, 150
        assertEquals(300L, d.rxBytes)
        assertEquals(150L, d.txBytes)
    }

    @Test
    fun update_handlesZeroDelta_whenCountersUnchanged() {
        tracker.update(500L, 200L)
        val d = tracker.update(500L, 200L)
        assertEquals(0L, d.rxBytes)
        assertEquals(0L, d.txBytes)
    }

    @Test
    fun update_handlesLargeCounters() {
        val bigBase = Long.MAX_VALUE / 2
        tracker.update(bigBase, bigBase)
        val d = tracker.update(bigBase + 999_999L, bigBase + 123_456L)
        assertEquals(999_999L, d.rxBytes)
        assertEquals(123_456L, d.txBytes)
    }

    // ── Counter reset / reboot ────────────────────────────────────────────────

    @Test
    fun update_returnsZero_whenRxDrops() {
        tracker.update(5_000L, 1_000L)
        val d = tracker.update(100L, 1_200L)   // rx reset
        assertEquals("rxBytes", 0L, d.rxBytes)
        assertEquals("txBytes", 0L, d.txBytes)
    }

    @Test
    fun update_returnsZero_whenTxDrops() {
        tracker.update(1_000L, 5_000L)
        val d = tracker.update(1_200L, 100L)   // tx reset
        assertEquals(0L, d.rxBytes)
        assertEquals(0L, d.txBytes)
    }

    @Test
    fun update_returnsZero_whenBothDrop() {
        tracker.update(5_000L, 5_000L)
        val d = tracker.update(0L, 0L)
        assertEquals(0L, d.rxBytes)
        assertEquals(0L, d.txBytes)
    }

    @Test
    fun update_resumesNormalTracking_afterCounterReset() {
        tracker.update(5_000L, 5_000L)
        tracker.update(100L, 100L)              // reset — baseline now 100/100
        val d = tracker.update(600L, 400L)      // delta = 500, 300
        assertEquals("rx after reset", 500L, d.rxBytes)
        assertEquals("tx after reset", 300L, d.txBytes)
    }

    @Test
    fun update_handlesMultipleConsecutiveResets() {
        tracker.update(5_000L, 5_000L)
        tracker.update(0L, 0L)                  // reset 1
        tracker.update(5_000L, 5_000L)
        tracker.update(0L, 0L)                  // reset 2
        val d = tracker.update(300L, 200L)      // 300, 200 from baseline 0
        assertEquals(300L, d.rxBytes)
        assertEquals(200L, d.txBytes)
    }

    // ── reset() ───────────────────────────────────────────────────────────────

    @Test
    fun reset_causesNextUpdateToReturnZero() {
        tracker.update(1_000L, 500L)
        tracker.reset()
        val d = tracker.update(1_500L, 700L)    // should re-baseline, return 0
        assertEquals(0L, d.rxBytes)
        assertEquals(0L, d.txBytes)
    }

    @Test
    fun reset_allowsNormalTrackingOnSubsequentCalls() {
        tracker.update(1_000L, 500L)
        tracker.reset()
        tracker.update(100L, 50L)               // new baseline
        val d = tracker.update(300L, 150L)      // delta = 200, 100
        assertEquals(200L, d.rxBytes)
        assertEquals(100L, d.txBytes)
    }

    // ── isUninitialized ───────────────────────────────────────────────────────

    @Test fun isUninitialized_trueBeforeFirstUpdate()  = assertTrue(tracker.isUninitialized)

    @Test
    fun isUninitialized_falseAfterFirstUpdate() {
        tracker.update(0L, 0L)
        assertFalse(tracker.isUninitialized)
    }

    @Test
    fun isUninitialized_trueAfterReset() {
        tracker.update(0L, 0L)
        tracker.reset()
        assertTrue(tracker.isUninitialized)
    }
}
