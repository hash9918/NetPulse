package com.netpulse.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row = one calendar day of network usage for this device.
 *
 * All byte fields store **cumulative daily totals** (not raw counter values).
 * They are updated by adding deltas via [DailyUsageDao.addBytes], never by
 * overwriting with raw TrafficStats counters (which reset on reboot).
 *
 * @param date       ISO-8601 local date, "yyyy-MM-dd", e.g. "2024-03-15".
 *                   Uses the device's default time zone (see [UsageRepositoryImpl]).
 * @param mobileRx   Bytes received over mobile data for this day.
 * @param mobileTx   Bytes transmitted over mobile data for this day.
 * @param wifiRx     Bytes received over Wi-Fi for this day.
 * @param wifiTx     Bytes transmitted over Wi-Fi for this day.
 */
@Entity(tableName = "daily_usage")
data class DailyUsageEntity(
    @PrimaryKey val date: String,
    val mobileRx: Long = 0L,
    val mobileTx: Long = 0L,
    val wifiRx: Long = 0L,
    val wifiTx: Long = 0L,
)
