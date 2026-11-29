package com.netpulse.app.util

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for [DateUtils].
 * Covers normal months, 30-day months, 31-day months, and leap year edge cases.
 */
class DateUtilsTest {

    // ══════════════════════════════════════════════════════════════════════════
    // today()
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    fun today_matchesLocalDateNow() {
        val expected = LocalDate.now().format(DateUtils.DATE_FORMATTER)
        assertEquals(expected, DateUtils.today())
    }

    @Test
    fun today_matchesIso8601Pattern() {
        assertTrue(
            DateUtils.today().matches(Regex("""\d{4}-\d{2}-\d{2}""")),
        )
    }

    // ══════════════════════════════════════════════════════════════════════════
    // startOfMonth()
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun startOfMonth_january()  = assertEquals("2024-01-01", DateUtils.startOfMonth(YearMonth.of(2024, 1)))
    @Test fun startOfMonth_march()    = assertEquals("2024-03-01", DateUtils.startOfMonth(YearMonth.of(2024, 3)))
    @Test fun startOfMonth_july()     = assertEquals("2024-07-01", DateUtils.startOfMonth(YearMonth.of(2024, 7)))
    @Test fun startOfMonth_october()  = assertEquals("2024-10-01", DateUtils.startOfMonth(YearMonth.of(2024, 10)))
    @Test fun startOfMonth_december() = assertEquals("2024-12-01", DateUtils.startOfMonth(YearMonth.of(2024, 12)))

    @Test
    fun startOfMonth_singleDigitMonthIsPadded() =
        // month 3 → "03" not "3"
        assertEquals("2024-03-01", DateUtils.startOfMonth(YearMonth.of(2024, 3)))

    // ══════════════════════════════════════════════════════════════════════════
    // endOfMonth() – 31-day months
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun endOfMonth_january()  = assertEquals("2024-01-31", DateUtils.endOfMonth(YearMonth.of(2024, 1)))
    @Test fun endOfMonth_march()    = assertEquals("2024-03-31", DateUtils.endOfMonth(YearMonth.of(2024, 3)))
    @Test fun endOfMonth_may()      = assertEquals("2024-05-31", DateUtils.endOfMonth(YearMonth.of(2024, 5)))
    @Test fun endOfMonth_july()     = assertEquals("2024-07-31", DateUtils.endOfMonth(YearMonth.of(2024, 7)))
    @Test fun endOfMonth_august()   = assertEquals("2024-08-31", DateUtils.endOfMonth(YearMonth.of(2024, 8)))
    @Test fun endOfMonth_october()  = assertEquals("2024-10-31", DateUtils.endOfMonth(YearMonth.of(2024, 10)))
    @Test fun endOfMonth_december() = assertEquals("2024-12-31", DateUtils.endOfMonth(YearMonth.of(2024, 12)))

    // ── 30-day months ─────────────────────────────────────────────────────────

    @Test fun endOfMonth_april()     = assertEquals("2024-04-30", DateUtils.endOfMonth(YearMonth.of(2024, 4)))
    @Test fun endOfMonth_june()      = assertEquals("2024-06-30", DateUtils.endOfMonth(YearMonth.of(2024, 6)))
    @Test fun endOfMonth_september() = assertEquals("2024-09-30", DateUtils.endOfMonth(YearMonth.of(2024, 9)))
    @Test fun endOfMonth_november()  = assertEquals("2024-11-30", DateUtils.endOfMonth(YearMonth.of(2024, 11)))

    // ── February: leap year rules ─────────────────────────────────────────────

    @Test
    fun endOfMonth_february_leapYear2024() =
        // 2024 ÷ 4 = 506, ÷ 100 ≠ 0 → leap
        assertEquals("2024-02-29", DateUtils.endOfMonth(YearMonth.of(2024, 2)))

    @Test
    fun endOfMonth_february_nonLeapYear2023() =
        assertEquals("2023-02-28", DateUtils.endOfMonth(YearMonth.of(2023, 2)))

    @Test
    fun endOfMonth_february_leapYear2000() =
        // 2000 ÷ 400 = 5 → leap (exception to the ÷100 rule)
        assertEquals("2000-02-29", DateUtils.endOfMonth(YearMonth.of(2000, 2)))

    @Test
    fun endOfMonth_february_nonLeapYear1900() =
        // 1900 ÷ 100 = 19 but 1900 ÷ 400 ≠ 0 → NOT a leap year
        assertEquals("1900-02-28", DateUtils.endOfMonth(YearMonth.of(1900, 2)))

    @Test
    fun endOfMonth_february_leapYear1600() =
        // 1600 ÷ 400 = 4 → leap
        assertEquals("1600-02-29", DateUtils.endOfMonth(YearMonth.of(1600, 2)))

    // ══════════════════════════════════════════════════════════════════════════
    // daysInMonth()
    // ══════════════════════════════════════════════════════════════════════════

    @Test fun daysInMonth_january()           = assertEquals(31, DateUtils.daysInMonth(YearMonth.of(2024,  1)))
    @Test fun daysInMonth_february_leap()     = assertEquals(29, DateUtils.daysInMonth(YearMonth.of(2024,  2)))
    @Test fun daysInMonth_february_nonLeap()  = assertEquals(28, DateUtils.daysInMonth(YearMonth.of(2023,  2)))
    @Test fun daysInMonth_february_leap2000() = assertEquals(29, DateUtils.daysInMonth(YearMonth.of(2000,  2)))
    @Test fun daysInMonth_february_1900()     = assertEquals(28, DateUtils.daysInMonth(YearMonth.of(1900,  2)))
    @Test fun daysInMonth_march()             = assertEquals(31, DateUtils.daysInMonth(YearMonth.of(2024,  3)))
    @Test fun daysInMonth_april()             = assertEquals(30, DateUtils.daysInMonth(YearMonth.of(2024,  4)))
    @Test fun daysInMonth_june()              = assertEquals(30, DateUtils.daysInMonth(YearMonth.of(2024,  6)))
    @Test fun daysInMonth_september()         = assertEquals(30, DateUtils.daysInMonth(YearMonth.of(2024,  9)))
    @Test fun daysInMonth_december()          = assertEquals(31, DateUtils.daysInMonth(YearMonth.of(2024, 12)))

    // ══════════════════════════════════════════════════════════════════════════
    // DATE_FORMATTER
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    fun dateFormatter_padsSingleDigitDayAndMonth() {
        // March 5 → "2024-03-05" (not "2024-3-5")
        val date = LocalDate.of(2024, 3, 5)
        assertEquals("2024-03-05", date.format(DateUtils.DATE_FORMATTER))
    }

    @Test
    fun dateFormatter_handlesLastDayOfYear() {
        val date = LocalDate.of(2024, 12, 31)
        assertEquals("2024-12-31", date.format(DateUtils.DATE_FORMATTER))
    }

    @Test
    fun startAndEndOfMonth_formAValidBetweenPair() {
        val ym    = YearMonth.of(2024, 2)
        val start = DateUtils.startOfMonth(ym)
        val end   = DateUtils.endOfMonth(ym)
        // Lexicographic order must hold (required by Room BETWEEN query)
        assertTrue("start '$start' must be <= end '$end'", start <= end)
    }
}
