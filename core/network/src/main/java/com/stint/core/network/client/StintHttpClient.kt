package com.stint.core.network.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object StintHttpClient {

    val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    coerceInputValues = true
                    encodeDefaults = true
                })
            }

            install(io.ktor.client.plugins.websocket.WebSockets) {
                pingIntervalMillis = 15_000
                maxFrameSize = Long.MAX_VALUE
            }

            install(HttpTimeout) {
                requestTimeoutMillis = 15000L
                connectTimeoutMillis = 10000L
                socketTimeoutMillis = 15000L
            }

            defaultRequest {
                header(HttpHeaders.UserAgent, "StintApp/1.0.0 (Android; +https://github.com/maurelfabian23/stint-app-2)")
                header(HttpHeaders.Accept, "application/json")
            }
        }
    }
}
