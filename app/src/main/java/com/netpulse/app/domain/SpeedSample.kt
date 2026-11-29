package com.netpulse.app.domain

/**
 * Immutable snapshot of download/upload speeds for a single measurement interval.
 *
 * Both values are in **bytes per second** (not bits). Convert to bits in
 * [com.netpulse.app.util.ByteFormatter.formatSpeed] when the user has chosen
 * the bits display mode.
 *
 * @param downBytesPerSec Bytes received per second (download).
 * @param upBytesPerSec   Bytes transmitted per second (upload).
 */
data class SpeedSample(
    val downBytesPerSec: Double,
    val upBytesPerSec: Double,
) {
    companion object {
        /** Canonical zero-speed value; used as a safe return for edge cases. */
        val ZERO = SpeedSample(downBytesPerSec = 0.0, upBytesPerSec = 0.0)
    }
}
