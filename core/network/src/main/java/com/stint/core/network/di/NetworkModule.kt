package com.stint.core.network.di

import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.api.RelayApi
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.datasource.FirestorePastRacesDataSource
import com.stint.core.network.datasource.PastRacesDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import javax.inject.Singleton

/** Remote access for the whole app: one HTTP client and one instance of each API / data source. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = StintHttpClient.client

    @Provides
    @Singleton
    fun provideJolpicaApi(client: HttpClient): JolpicaApi = JolpicaApi(client)

    @Provides
    @Singleton
    fun provideOpenF1Api(client: HttpClient): OpenF1Api = OpenF1Api(client)

    @Provides
    @Singleton
    fun provideRelayApi(client: HttpClient): RelayApi = RelayApi(client)

    @Provides
    @Singleton
    fun providePastRacesDataSource(): PastRacesDataSource = FirestorePastRacesDataSource()
}
