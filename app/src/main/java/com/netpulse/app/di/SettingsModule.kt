package com.netpulse.app.di

import com.netpulse.app.data.SettingsRepository
import com.netpulse.app.data.SettingsRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Replaces the Part 8 temporary stub with the DataStore-backed [SettingsRepositoryImpl].
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
