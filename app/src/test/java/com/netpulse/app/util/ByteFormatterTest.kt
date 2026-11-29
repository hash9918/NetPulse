package com.netpulse.app.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM unit tests for [ByteFormatter].
 *
 * We set [Locale.US] as the default before each test so that assertions are
 * locale-independent. Production code that calls [ByteFormatter.formatBytes]
 * and [ByteFormatter.formatSpeed] will honour the actual device locale
 * (via Kotlin's `String.format` which uses [Locale.getDefault]).
 * [ByteFormatter.formatCompactForIcon] always uses [Locale.US] internally.
 */
class ByteFormatterTest {

    @Before
    fun setLocale() = Locale.setDefault(Locale.US)

    // ══════════════════════════════════════════════════════════════════════════
    // formatBytes – binary (1 024)
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun bytes_zero()           = assertEquals("0 B",    ByteFormatter.formatBytes(0L))
    @Test fun bytes_negative()       = assertEquals("0 B",    ByteFormatter.formatBytes(-1L))
    @Test fun bytes_one()            = assertEquals("1 B",    ByteFormatter.formatBytes(1L))
    @Test fun bytes_1023_binary()    = assertEquals("1023 B", ByteFormatter.formatBytes(1_023L, useBinary = true))
    @Test fun bytes_1024_binary()    = assertEquals("1.00 KB",ByteFormatter.formatBytes(1_024L, useBinary = true))

    @Test
    fun bytes_1MB_binary() =
        assertEquals("1.00 MB", ByteFormatter.formatBytes(1_024L * 1_024L, useBinary = true))

    @Test
    fun bytes_1GB_binary() =
        assertEquals("1.00 GB", ByteFormatter.formatBytes(1_024L * 1_024L * 1_024L, useBinary = true))

    @Test
    fun bytes_1TB_binary() =
        assertEquals("1.00 TB", ByteFormatter.formatBytes(1_024L * 1_024L * 1_024L * 1_024L, useBinary = true))

    @Test
    fun bytes_1_5KB_binary() {
        // 1536 B = 1.5 KiB
        assertEquals("1.50 KB", ByteFormatter.formatBytes(1_536L, useBinary = true))
    }

    @Test
    fun bytes_longMaxValue_doesNotThrow() {
        // Should format as a very large TB value without overflow
        val result = ByteFormatter.formatBytes(Long.MAX_VALUE, useBinary = true)
        assertTrue("Should end with TB", result.endsWith("TB"))
    }

    // ══════════════════════════════════════════════════════════════════════════
    // formatBytes – decimal (1 000)
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun bytes_999_decimal_staysInB()  = assertEquals("999 B",    ByteFormatter.formatBytes(999L, useBinary = false))
    @Test fun bytes_1000_decimal_isKB()     = assertEquals("1.00 KB",  ByteFormatter.formatBytes(1_000L, useBinary = false))
    @Test fun bytes_1MB_decimal()           = assertEquals("1.00 MB",  ByteFormatter.formatBytes(1_000_000L, useBinary = false))
    @Test fun bytes_1GB_decimal()           = assertEquals("1.00 GB",  ByteFormatter.formatBytes(1_000_000_000L, useBinary = false))
    @Test fun bytes_1TB_decimal()           = assertEquals("1.00 TB",  ByteFormatter.formatBytes(1_000_000_000_000L, useBinary = false))

    @Test
    fun bytes_boundary_1024_vs_1000() {
        // 1 024 B with decimal (1 000) → 1.02 KB
        assertEquals("1.02 KB", ByteFormatter.formatBytes(1_024L, useBinary = false))
    }

    // ══════════════════════════════════════════════════════════════════════════
    // formatSpeed – bytes mode
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun speed_zero_bytes()     = assertEquals("0 B/s",   ByteFormatter.formatSpeed(0.0,  useBits = false))
    @Test fun speed_negative_bytes() = assertEquals("0 B/s",   ByteFormatter.formatSpeed(-1.0, useBits = false))
    @Test fun speed_999Bs()          = assertEquals("999 B/s", ByteFormatter.formatSpeed(999.0, useBits = false))
    @Test fun speed_1000Bs_isKBs()   = assertEquals("1.0 KB/s",ByteFormatter.formatSpeed(1_000.0, useBits = false))
    @Test fun speed_1MBs()           = assertEquals("1.0 MB/s",ByteFormatter.formatSpeed(1_000_000.0, useBits = false))
    @Test fun speed_1GBs()           = assertEquals("1.0 GB/s",ByteFormatter.formatSpeed(1_000_000_000.0, useBits = false))

    @Test
    fun speed_2point4MBs() =
        assertEquals("2.4 MB/s", ByteFormatter.formatSpeed(2_400_000.0, useBits = false))

    @Test
    fun speed_subByte_roundsDown() {
        // 0.9 B/s → "0 B/s" (toLong truncates)
        assertEquals("0 B/s", ByteFormatter.formatSpeed(0.9, useBits = false))
    }

    // ══════════════════════════════════════════════════════════════════════════
    // formatSpeed – bits mode
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun speed_zero_bits()     = assertEquals("0 bps",    ByteFormatter.formatSpeed(0.0,  useBits = true))
    @Test fun speed_negative_bits() = assertEquals("0 bps",    ByteFormatter.formatSpeed(-1.0, useBits = true))

    @Test
    fun speed_125Bs_is1Kbps() {
        // 125 B/s × 8 = 1 000 bps = 1.0 Kbps
        assertEquals("1.0 Kbps", ByteFormatter.formatSpeed(125.0, useBits = true))
    }

    @Test
    fun speed_125KBs_is1Mbps() {
        // 125 000 B/s × 8 = 1 000 000 bps = 1.0 Mbps
        assertEquals("1.0 Mbps", ByteFormatter.formatSpeed(125_000.0, useBits = true))
    }

    @Test
    fun speed_19point2Mbps() {
        // 2 400 000 B/s × 8 = 19 200 000 bps = 19.2 Mbps
        assertEquals("19.2 Mbps", ByteFormatter.formatSpeed(2_400_000.0, useBits = true))
    }

    @Test
    fun speed_125MBs_is1Gbps() {
        assertEquals("1.0 Gbps", ByteFormatter.formatSpeed(125_000_000.0, useBits = true))
    }

    @Test
    fun speed_999Bs_bitsMode() {
        // 999 B/s × 8 = 7 992 bps → 8.0 Kbps (rounded to 1 dp)
        assertEquals("8.0 Kbps", ByteFormatter.formatSpeed(999.0, useBits = true))
    }

    // ══════════════════════════════════════════════════════════════════════════
    // formatCompactForIcon
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun compact_zero()       = assertEquals(Pair("0",   "B"), ByteFormatter.formatCompactForIcon(0.0))
    @Test fun compact_negative()   = assertEquals(Pair("0",   "B"), ByteFormatter.formatCompactForIcon(-100.0))
    @Test fun compact_1Bs()        = assertEquals(Pair("1",   "B"), ByteFormatter.formatCompactForIcon(1.0))
    @Test fun compact_850Bs()      = assertEquals(Pair("850", "B"), ByteFormatter.formatCompactForIcon(850.0))
    @Test fun compact_999Bs()      = assertEquals(Pair("999", "B"), ByteFormatter.formatCompactForIcon(999.0))
    @Test fun compact_1KBs()       = assertEquals(Pair("1.0", "K"), ByteFormatter.formatCompactForIcon(1_000.0))
    @Test fun compact_1point5KBs() = assertEquals(Pair("1.5", "K"), ByteFormatter.formatCompactForIcon(1_500.0))
    @Test fun compact_9point9KBs() = assertEquals(Pair("9.9", "K"), ByteFormatter.formatCompactForIcon(9_900.0))
    @Test fun compact_10KBs()      = assertEquals(Pair("10",  "K"), ByteFormatter.formatCompactForIcon(10_000.0))
    @Test fun compact_85KBs()      = assertEquals(Pair("85",  "K"), ByteFormatter.formatCompactForIcon(85_000.0))
    @Test fun compact_850KBs()     = assertEquals(Pair("850", "K"), ByteFormatter.formatCompactForIcon(850_000.0))
    @Test fun compact_1MBs()       = assertEquals(Pair("1.0", "M"), ByteFormatter.formatCompactForIcon(1_000_000.0))
    @Test fun compact_2point4MBs() = assertEquals(Pair("2.4", "M"), ByteFormatter.formatCompactForIcon(2_400_000.0))
    @Test fun compact_999MBs()     = assertEquals(Pair("999", "M"), ByteFormatter.formatCompactForIcon(999_000_000.0))
    @Test fun compact_1GBs()       = assertEquals(Pair("1.0", "G"), ByteFormatter.formatCompactForIcon(1_000_000_000.0))
    @Test fun compact_10GBs()      = assertEquals(Pair("10",  "G"), ByteFormatter.formatCompactForIcon(10_000_000_000.0))

    @Test
    fun compact_numberText_isAtMost3Chars_across_all_ranges() {
        listOf(
            0.0, 1.0, 999.0,
            1_000.0, 9_900.0, 10_000.0, 999_000.0,
            1_000_000.0, 9_900_000.0, 999_000_000.0,
            1_000_000_000.0, 9_900_000_000.0, 999_000_000_000.0,
        ).forEach { speed ->
            val (num, unit) = ByteFormatter.formatCompactForIcon(speed)
            assertTrue(
                "numberText '$num' (unit '$unit') exceeds 3 chars for input $speed",
                num.length <= 3,
            )
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // formatForStatusBar
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun statusBar_zero_bytes()     = assertEquals(Pair("0",   "B/s"),  ByteFormatter.formatForStatusBar(0.0,         useBits = false))
    @Test fun statusBar_1KBs_bytes()     = assertEquals(Pair("1.0", "KB/s"), ByteFormatter.formatForStatusBar(1_000.0,     useBits = false))
    @Test fun statusBar_15KBs_bytes()    = assertEquals(Pair("15",  "KB/s"), ByteFormatter.formatForStatusBar(15_000.0,    useBits = false))
    @Test fun statusBar_2_4MBs_bytes()   = assertEquals(Pair("2.4", "MB/s"), ByteFormatter.formatForStatusBar(2_400_000.0, useBits = false))
    @Test fun statusBar_19_2Mbps_bits()  = assertEquals(Pair("19.2".take(3), "Mbps").let {
        // 2_400_000 B/s * 8 = 19.2 Mbps -> integer 19 in compactNum
        Pair("19", "Mbps")
    }, ByteFormatter.formatForStatusBar(2_400_000.0, useBits = true))
    @Test fun statusBar_1_5Mbps_bits()   = assertEquals(Pair("1.5", "Mbps"), ByteFormatter.formatForStatusBar(187_500.0,   useBits = true))
}
