package com.netpulse.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.netPulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "netpulse_preferences",
)

/**
 * DataStore-backed preferences repository for app-level flags.
 */
@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val isOnboardingCompleted: Flow<Boolean> = context.netPulseDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs[KEY_ONBOARDING_COMPLETED] ?: false }

    val isMonitoringEnabled: Flow<Boolean> = context.netPulseDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs[KEY_MONITORING_ENABLED] ?: false }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.netPulseDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.netPulseDataStore.edit { prefs ->
            prefs[KEY_MONITORING_ENABLED] = enabled
        }
    }

    private companion object {
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_MONITORING_ENABLED   = booleanPreferencesKey("monitoring_enabled")
    }
}
