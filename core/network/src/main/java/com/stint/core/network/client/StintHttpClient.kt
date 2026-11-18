package com.stint.core.network.client

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.io.IOException
import okhttp3.Cache

/** How aggressively failed requests are retried. */
data class RetryPolicy(
    val maxRetries: Int = 2,
    /** First backoff; doubles on every retry (500 ms, 1 s, ...). */
    val baseDelayMs: Long = 500L,
    val maxDelayMs: Long = 8_000L,
    /**
     * A `Retry-After` longer than this is NOT waited for inside the request (a request that hangs for
     * minutes is worse than a clear "rate limited" error the UI can show).
     */
    val maxHonoredRetryAfterSeconds: Long = 10L
)

object StintHttpClient {

    val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            configure(this)
            engine {
                // Honour the providers' Cache-Control: repeated identical calls cost no quota.
                StintNetworkConfig.httpCacheDir?.let { dir ->
                    config { cache(Cache(dir, HTTP_CACHE_BYTES)) }
                }
            }
        }
    }

    /**
     * Applies the app-wide behaviour to any engine (OkHttp in production, MockEngine in tests):
     * JSON, timeouts, typed errors for non-2xx responses and retry with backoff for 429/5xx/IO errors.
     */
    fun configure(config: HttpClientConfig<*>, retry: RetryPolicy = RetryPolicy()) = with(config) {
        // Non-2xx responses throw (and are turned into ApiException below) instead of being parsed as data.
        expectSuccess = true

        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                encodeDefaults = true
            })
        }

        install(WebSockets) {
            pingIntervalMillis = 15_000
            maxFrameSize = MAX_WEBSOCKET_FRAME_BYTES
        }

        install(HttpTimeout) {
            requestTimeoutMillis = 15_000L
            connectTimeoutMillis = 10_000L
            socketTimeoutMillis = 15_000L
        }

        install(HttpRequestRetry) {
            maxRetries = retry.maxRetries
            retryIf { _, response -> response.isRetryable(retry) }
            retryOnExceptionIf { _, cause -> cause is IOException && cause !is ApiException }
            // Exponential backoff; a (short) Retry-After header takes precedence over it.
            delayMillis(respectRetryAfterHeader = true) { attempt ->
                (retry.baseDelayMs shl (attempt - 1).coerceIn(0, 10)).coerceAtMost(retry.maxDelayMs)
            }
        }

        HttpResponseValidator {
            handleResponseExceptionWithRequest { cause, _ ->
                val response = (cause as? ResponseException)?.response ?: return@handleResponseExceptionWithRequest
                throw response.toApiException(cause)
            }
        }

        defaultRequest {
            header(HttpHeaders.UserAgent, "StintApp/1.0.0 (Android; +https://github.com/maurelfabian23/stint-app-2)")
            header(HttpHeaders.Accept, "application/json")
        }
    }

    private fun HttpResponse.isRetryable(retry: RetryPolicy): Boolean {
        val code = status.value
        return when {
            code == 429 -> (retryAfterSeconds() ?: 0L) <= retry.maxHonoredRetryAfterSeconds
            code in 500..599 -> true
            else -> false
        }
    }

    private fun HttpResponse.retryAfterSeconds(): Long? = headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull()

    private fun HttpResponse.toApiException(cause: Throwable): ApiException = when (val code = status.value) {
        429 -> ApiException.RateLimited(retryAfterSeconds(), cause)
        401, 403 -> ApiException.AccessDenied(code, cause)
        404 -> ApiException.NotFound(cause)
        in 500..599 -> ApiException.ServerError(code, cause)
        else -> ApiException.Unexpected(code, cause)
    }

    private const val HTTP_CACHE_BYTES = 10L * 1024 * 1024
    /** A live-timing frame is a few KB; 1 MB leaves ample room and bounds memory use. */
    private const val MAX_WEBSOCKET_FRAME_BYTES = 1L * 1024 * 1024
}
