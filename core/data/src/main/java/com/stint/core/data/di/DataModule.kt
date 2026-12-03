package com.stint.core.data.di

import android.content.Context
import com.stint.core.data.repository.AssetCircuitOutlines
import com.stint.core.data.repository.F1Repository
import com.stint.core.data.repository.F1RepositoryImpl
import com.stint.core.data.repository.IoDispatchedF1Repository
import com.stint.core.data.repository.LiveTimingRepository
import com.stint.core.data.repository.LiveTimingRepositoryImpl
import com.stint.core.database.StintDatabase
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.api.RelayApi
import com.stint.core.network.datasource.PastRacesDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * One instance of each repository for the whole app. Before DI every ViewModel built its own
 * repository (4-5 copies, each with separate in-memory caches and its own live-timing socket).
 */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideF1Repository(
        jolpica: JolpicaApi,
        openF1: OpenF1Api,
        pastRaces: PastRacesDataSource,
        database: StintDatabase,
        @ApplicationContext context: Context
    ): F1Repository = IoDispatchedF1Repository(
        F1RepositoryImpl(
            jolpica,
            openF1,
            databaseProvider = { database },
            pastRacesDataSource = pastRaces,
            circuitOutlines = AssetCircuitOutlines(context)
        )
    )

    @Provides
    @Singleton
    fun provideLiveTimingRepository(relayApi: RelayApi, f1Repository: F1Repository): LiveTimingRepository =
        LiveTimingRepositoryImpl(relayApi = relayApi, fallbackRepository = f1Repository)
}
