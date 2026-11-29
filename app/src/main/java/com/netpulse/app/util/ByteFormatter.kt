package com.netpulse.app.util

import java.util.Locale

/**
 * Stateless formatting utilities for byte counts and network speeds.
 *
 * **No Android dependencies** — this object is safe to use in pure-JVM
 * unit tests and in any layer (domain, service, UI).
 *
 * ### Unit conventions
 * | Function           | Divisor | Display labels          |
 * |--------------------|---------|-------------------------|
 * | formatBytes binary | 1 024   | B / KB / MB / GB / TB   |
 * | formatBytes SI     | 1 000   | B / KB / MB / GB / TB   |
 * | formatSpeed bytes  | 1 000   | B/s / KB/s / MB/s / GB/s|
 * | formatSpeed bits   | 1 000   | bps / Kbps / Mbps / Gbps|
 * | formatCompact*     | 1 000   | B / K / M / G           |
 *
 * Speed always uses 1 000-based divisors because network throughput is
 * conventionally expressed in SI (Mbps = 1 000 000 bps, not 1 048 576).
 */
object ByteFormatter {

    private val BYTE_UNITS        = arrayOf("B",   "KB",   "MB",   "GB",   "TB")
    private val SPEED_BYTE_UNITS  = arrayOf("B/s", "KB/s", "MB/s", "GB/s", "TB/s")
    private val SPEED_BIT_UNITS   = arrayOf("bps", "Kbps", "Mbps", "Gbps", "Tbps")

    // ── formatBytes ───────────────────────────────────────────────────────────

    /**
     * Formats a byte count with automatic unit selection and two decimal places.
     *
     * @param bytes     Raw byte count. Negative values are shown as "0 B".
     * @param useBinary `true`  → 1 024-based divisor ("binary")
     *                  `false` → 1 000-based divisor (SI / decimal)
     *
     * Examples (binary):
     *   0 → "0 B",  1 023 → "1023 B",  1 024 → "1.00 KB",  1 048 576 → "1.00 MB"
     *
     * Examples (decimal):
     *   999 → "999 B",  1 000 → "1.00 KB",  1 000 000 → "1.00 MB"
     */
    fun formatBytes(bytes: Long, useBinary: Boolean = true): String {
        if (bytes < 0L) return "0 B"
        val threshold = if (useBinary) 1_024.0 else 1_000.0
        // Avoid dividing small values; return raw byte count in "B".
        if (bytes < threshold) return "$bytes B"

        var value     = bytes.toDouble() / threshold
        var unitIndex = 1  // start at KB/KiB

        while (value >= threshold && unitIndex < BYTE_UNITS.lastIndex) {
            value     /= threshold
            unitIndex++
        }
        return "%.2f ${BYTE_UNITS[unitIndex]}".format(value)
    }

    // ── formatSpeed ───────────────────────────────────────────────────────────

    /**
     * Formats a network speed with one decimal place (or integer for sub-1 K).
     *
     * @param bytesPerSec Raw speed in bytes per second.
     *                    Negative values → "0 B/s" or "0 bps".
     * @param useBits     `false` (default) → byte-per-second labels (KB/s …)
     *                    `true`            → bit-per-second labels  (Kbps …)
     *
     * Examples (bytes):  0.0 → "0 B/s",  2 400 000.0 → "2.4 MB/s"
     * Examples (bits):   0.0 → "0 bps",  2 400 000.0 → "19.2 Mbps"
     */
    fun formatSpeed(bytesPerSec: Double, useBits: Boolean = false): String {
        if (bytesPerSec < 0.0) return if (useBits) "0 bps" else "0 B/s"

        val value  = if (useBits) bytesPerSec * 8.0 else bytesPerSec
        val units  = if (useBits) SPEED_BIT_UNITS else SPEED_BYTE_UNITS
        val factor = 1_000.0

        // Sub-1K: show as integer with no decimal (e.g. "999 B/s", "0 bps")
        if (value < factor) return "${value.toLong()} ${units[0]}"

        var v   = value / factor
        var idx = 1  // start at K-unit

        while (v >= factor && idx < units.lastIndex) {
            v   /= factor
            idx++
        }
        return "%.1f ${units[idx]}".format(v)
    }

    // ── formatCompactForIcon ──────────────────────────────────────────────────

    /**
     * Returns `Pair(numberText, unitSuffix)` for use in notification icons
     * and status-bar overlays where horizontal space is tightly constrained.
     *
     * **Guarantee:** `numberText` is **at most 3 characters**, always
     * formatted with [Locale.US] (dot as decimal separator) regardless of
     * the device locale — so the caller can rely on a fixed character budget
     * for bitmap/canvas rendering.
     *
     * Ranges and examples:
     * ```
     *       0 B/s  → ("0",   "B")
     *     850 B/s  → ("850", "B")
     *   1 500 B/s  → ("1.5", "K")   [1.0 – 9.9 K: one decimal]
     *  85 000 B/s  → ("85",  "K")   [10 – 999 K:  integer]
     * 850 000 B/s  → ("850", "K")
     *   2.4 MB/s   → ("2.4", "M")
     *   1.0 GB/s   → ("1.0", "G")
     * ```
     *
     * Always uses 1 000-based divisors (consistent with [formatSpeed]).
     */
    fun formatCompactForIcon(bytesPerSec: Double): Pair<String, String> {
        if (bytesPerSec < 0.0) return Pair("0", "B")
        return when {
            bytesPerSec < 1_000.0         -> Pair(bytesPerSec.toLong().toString(), "B")
            bytesPerSec < 1_000_000.0     -> Pair(compactNum(bytesPerSec / 1_000.0),         "K")
            bytesPerSec < 1_000_000_000.0 -> Pair(compactNum(bytesPerSec / 1_000_000.0),     "M")
            else                           -> Pair(compactNum(bytesPerSec / 1_000_000_000.0), "G")
        }
    }

    /**
     * Returns `Pair(numberText, unitText)` formatted for the stacked two-line
     * status bar icon (e.g., `"2.4"` / `"MB/s"` or `"19.2"` / `"Mbps"`).
     */
    fun formatForStatusBar(
        bytesPerSec: Double,
        useBits: Boolean = false,
    ): Pair<String, String> {
        val safeBytes = if (bytesPerSec < 0.0) 0.0 else bytesPerSec
        val value = if (useBits) safeBytes * 8.0 else safeBytes

        val unitB = if (useBits) "bps" else "B/s"
        val unitK = if (useBits) "Kbps" else "KB/s"
        val unitM = if (useBits) "Mbps" else "MB/s"
        val unitG = if (useBits) "Gbps" else "GB/s"

        return when {
            value < 1_000.0         -> Pair(value.toLong().toString(), unitB)
            value < 1_000_000.0     -> Pair(compactNum(value / 1_000.0), unitK)
            value < 1_000_000_000.0 -> Pair(compactNum(value / 1_000_000.0), unitM)
            else                    -> Pair(compactNum(value / 1_000_000_000.0), unitG)
        }
    }

    /**
     * Formats a [Double] in `[1.0, 1 000.0)` to at most 3 characters:
     * - `[1.0, 10.0)` → one decimal place: "1.0" … "9.9"
     * - `[10.0, 1 000.0)` → integer: "10" … "999"
     *
     * Edge case: 9.95 rounds to "10.0" under "%.1f" (4 chars) → returned as "10".
     */
    private fun compactNum(v: Double): String =
        if (v < 10.0) {
            val s = String.format(Locale.US, "%.1f", v)
            if (s == "10.0") "10" else s   // rounding pushed past single digit
        } else {
            v.toInt().toString()
        }
}
