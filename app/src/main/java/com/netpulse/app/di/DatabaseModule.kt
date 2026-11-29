package com.netpulse.app.di

import android.content.Context
import androidx.room.Room
import com.netpulse.app.data.AppDatabase
import com.netpulse.app.data.DailyUsageDao
import com.netpulse.app.data.UsageRepository
import com.netpulse.app.data.UsageRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module that provides the Room database, DAO, and [UsageRepository].
 *
 * - @Provides functions live in the companion object (required because
 *   the outer class is abstract in order to host @Binds).
 * - @Binds wires the [UsageRepositoryImpl] to the [UsageRepository] interface
 *   without an extra wrapper function.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    /**
     * Binds the concrete [UsageRepositoryImpl] to the [UsageRepository]
     * interface. Hilt constructs [UsageRepositoryImpl] automatically via its
     * @Inject constructor, injecting the [DailyUsageDao] provided below.
     */
    @Binds
    @Singleton
    abstract fun bindUsageRepository(impl: UsageRepositoryImpl): UsageRepository

    companion object {

        @Provides
        @Singleton
        fun provideAppDatabase(
            @ApplicationContext context: Context,
        ): AppDatabase = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "netpulse.db",
        )
            // No migrations in v1; a future part will add fallbackToDestructiveMigration
            // or proper migration objects when the schema changes.
            .build()

        @Provides
        @Singleton
        fun provideDailyUsageDao(db: AppDatabase): DailyUsageDao =
            db.dailyUsageDao()
    }
}
