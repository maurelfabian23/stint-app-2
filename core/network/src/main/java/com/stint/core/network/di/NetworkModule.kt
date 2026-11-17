package com.stint.core.network.di

import com.stint.core.database.StintDatabase
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.repository.F1Repository
import com.stint.core.network.repository.F1RepositoryImpl
import com.stint.core.network.repository.IoDispatchedF1Repository
import com.stint.core.network.repository.LiveTimingRepository
import com.stint.core.network.repository.LiveTimingRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import javax.inject.Singleton

/**
 * One instance of each repository for the whole app. Before DI every ViewModel built its own
 * repository (4-5 copies, each with separate in-memory caches and its own live-timing socket).
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = StintHttpClient.client

    @Provides
    @Singleton
    fun provideF1Repository(client: HttpClient, database: StintDatabase): F1Repository =
        IoDispatchedF1Repository(F1RepositoryImpl(client, databaseProvider = { database }))

    @Provides
    @Singleton
    fun provideLiveTimingRepository(client: HttpClient, f1Repository: F1Repository): LiveTimingRepository =
        LiveTimingRepositoryImpl(client = client, fallbackRepository = f1Repository)
}
