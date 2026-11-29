package com.netpulse.app.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Date utilities that return "yyyy-MM-dd" strings aligned with the
 * device's **default system time zone** (via [LocalDate.now]).
 *
 * [java.time.LocalDate] and [java.time.YearMonth] are available natively on
 * minSdk 26 (Android 8.0 / API 26) without core library desugaring.
 *
 * **No Android dependencies** — safe for pure-JVM unit tests.
 */
object DateUtils {

    /**
     * ISO-8601 "yyyy-MM-dd" formatter shared across the app.
     * [DateTimeFormatter] is immutable and thread-safe.
     *
     * Exposed as a constant so other classes (e.g. [com.netpulse.app.data.UsageRepositoryImpl])
     * can reuse it without duplicating the pattern string.
     */
    val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Returns today's date in the device's local time zone, formatted as
     * "yyyy-MM-dd".  Uses [LocalDate.now] which reads [java.time.ZoneId.systemDefault].
     */
    fun today(): String = LocalDate.now().format(DATE_FORMATTER)

    /**
     * Returns the first calendar day of [yearMonth] as a "yyyy-MM-dd" string.
     *
     * Example: `YearMonth.of(2024, 3)` → `"2024-03-01"`
     */
    fun startOfMonth(yearMonth: YearMonth): String =
        yearMonth.atDay(1).format(DATE_FORMATTER)

    /**
     * Returns the last calendar day of [yearMonth] as a "yyyy-MM-dd" string.
     * Correctly handles leap years via [YearMonth.atEndOfMonth].
     *
     * Examples:
     * - `YearMonth.of(2024, 2)` → `"2024-02-29"` (2024 is a leap year)
     * - `YearMonth.of(2023, 2)` → `"2023-02-28"`
     * - `YearMonth.of(1900, 2)` → `"1900-02-28"` (1900 not a leap year: ÷100 but ÷400)
     */
    fun endOfMonth(yearMonth: YearMonth): String =
        yearMonth.atEndOfMonth().format(DATE_FORMATTER)

    /**
     * Returns the number of days in [yearMonth] as an [Int].
     * Correctly handles leap years.
     *
     * Examples: Feb 2024 → 29, Feb 2023 → 28, Dec 2024 → 31.
     */
    fun daysInMonth(yearMonth: YearMonth): Int =
        yearMonth.lengthOfMonth()
}
