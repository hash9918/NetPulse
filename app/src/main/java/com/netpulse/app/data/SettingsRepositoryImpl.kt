package com.netpulse.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "netpulse_settings",
)

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppSettings(
                speedUnit        = enumOrDefault(prefs[KEY_SPEED_UNIT], SpeedUnit.BYTES),
                statusBarMode    = enumOrDefault(prefs[KEY_STATUS_BAR_MODE], StatusBarMode.DOWNLOAD),
                updateInterval   = enumOrDefault(prefs[KEY_UPDATE_INTERVAL], UpdateInterval.ONE_SECOND),
                showOnLockScreen = prefs[KEY_SHOW_LOCK_SCREEN] ?: true,
                themeMode        = enumOrDefault(prefs[KEY_THEME_MODE], ThemeMode.SYSTEM),
                amoledBlack      = prefs[KEY_AMOLED_BLACK] ?: false,
                useBinaryUnits   = prefs[KEY_USE_BINARY_UNITS] ?: true,
            )
        }
        .distinctUntilChanged()

    override val useBinaryUnits: Flow<Boolean> = settings
        .map { it.useBinaryUnits }
        .distinctUntilChanged()

    override suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.settingsDataStore.edit { it[KEY_SPEED_UNIT] = unit.name }
    }

    override suspend fun setStatusBarMode(mode: StatusBarMode) {
        context.settingsDataStore.edit { it[KEY_STATUS_BAR_MODE] = mode.name }
    }

    override suspend fun setUpdateInterval(interval: UpdateInterval) {
        context.settingsDataStore.edit { it[KEY_UPDATE_INTERVAL] = interval.name }
    }

    override suspend fun setShowOnLockScreen(show: Boolean) {
        context.settingsDataStore.edit { it[KEY_SHOW_LOCK_SCREEN] = show }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    override suspend fun setAmoledBlack(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_AMOLED_BLACK] = enabled }
    }

    override suspend fun setUseBinaryUnits(useBinary: Boolean) {
        context.settingsDataStore.edit { it[KEY_USE_BINARY_UNITS] = useBinary }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
        if (raw == null) default else runCatching { enumValueOf<T>(raw) }.getOrDefault(default)

    private companion object {
        val KEY_SPEED_UNIT       = stringPreferencesKey("speed_unit")
        val KEY_STATUS_BAR_MODE  = stringPreferencesKey("status_bar_mode")
        val KEY_UPDATE_INTERVAL  = stringPreferencesKey("update_interval")
        val KEY_SHOW_LOCK_SCREEN = booleanPreferencesKey("show_on_lock_screen")
        val KEY_THEME_MODE       = stringPreferencesKey("theme_mode")
        val KEY_AMOLED_BLACK     = booleanPreferencesKey("amoled_black")
        val KEY_USE_BINARY_UNITS = booleanPreferencesKey("use_binary_units")
    }
}
