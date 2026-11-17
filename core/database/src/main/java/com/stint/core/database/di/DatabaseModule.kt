package com.stint.core.database.di

import android.content.Context
import com.stint.core.database.StintDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /** The single app-wide database instance (replaces the `StintDatabase.getInstance()` service locator). */
    @Provides
    @Singleton
    fun provideStintDatabase(@ApplicationContext context: Context): StintDatabase =
        StintDatabase.initialize(context)
}
