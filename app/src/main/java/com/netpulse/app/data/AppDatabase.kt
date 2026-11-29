package com.netpulse.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Single Room database for NetPulse.
 *
 * exportSchema = true: Room writes a JSON schema snapshot to
 * `app/schemas/com.netpulse.app.data.AppDatabase/<version>.json`
 * on every build (configured via `ksp { arg("room.schemaLocation", …) }`
 * in app/build.gradle.kts). Commit those files to source control so
 * Room can validate migrations automatically.
 *
 * Version history:
 *   1 – initial schema (DailyUsageEntity only)
 */
@Database(
    entities  = [DailyUsageEntity::class],
    version   = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dailyUsageDao(): DailyUsageDao
}
