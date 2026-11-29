package com.netpulse.app.data

import kotlinx.coroutines.flow.Flow

enum class SpeedUnit {
    BYTES,
    BITS,
}

enum class StatusBarMode {
    AUTO,
    DOWNLOAD,
    UPLOAD,
    TOTAL,
}

enum class UpdateInterval(val millis: Long) {
    ONE_SECOND(1_000L),
    TWO_SECONDS(2_000L),
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * Complete set of user-configurable preferences stored in DataStore.
 */
data class AppSettings(
    val speedUnit: SpeedUnit = SpeedUnit.BYTES,
    val statusBarMode: StatusBarMode = StatusBarMode.AUTO,
    val updateInterval: UpdateInterval = UpdateInterval.ONE_SECOND,
    val showOnLockScreen: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val useBinaryUnits: Boolean = true,
)

/**
 * Contract for observing and updating user preferences.
 */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    val useBinaryUnits: Flow<Boolean>

    suspend fun setSpeedUnit(unit: SpeedUnit)
    suspend fun setStatusBarMode(mode: StatusBarMode)
    suspend fun setUpdateInterval(interval: UpdateInterval)
    suspend fun setShowOnLockScreen(show: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAmoledBlack(enabled: Boolean)
    suspend fun setUseBinaryUnits(useBinary: Boolean)
}
