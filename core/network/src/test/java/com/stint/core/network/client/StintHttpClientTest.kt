package com.stint.core.network.client

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** Retry/backoff and typed errors of the app-wide HTTP configuration, driven through a MockEngine. */
class StintHttpClientTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    /** Replies with [statuses] in order (the last one repeats) and counts how many requests arrived. */
    private class Script(vararg val replies: Pair<HttpStatusCode, Map<String, String>>) {
        val requests = AtomicInteger()
    }

    private fun client(script: Script, retry: RetryPolicy = RetryPolicy(maxRetries = 2, baseDelayMs = 1)) =
        HttpClient(
            MockEngine {
                val n = script.requests.getAndIncrement()
                val (status, headers) = script.replies[minOf(n, script.replies.lastIndex)]
                if (status == HttpStatusCode.OK) {
                    respond("""{"ok":true}""", status, jsonHeaders)
                } else {
                    respondError(status, "error", headersOf(*headers.map { (k, v) -> k to listOf(v) }.toTypedArray()))
                }
            }
        ) { StintHttpClient.configure(this, retry) }

    private fun ok() = HttpStatusCode.OK to emptyMap<String, String>()
    private fun status(code: Int, vararg headers: Pair<String, String>) = HttpStatusCode.fromValue(code) to headers.toMap()

    private suspend fun HttpClient.fetch(): Map<String, Boolean> = get("https://example.test/x").body()

    @Test
    fun rateLimit_thenSuccess_isRetried() = runBlocking {
        val script = Script(status(429), ok())
        assertEquals(mapOf("ok" to true), client(script).fetch())
        assertEquals(2, script.requests.get())
    }

    @Test
    fun serverErrors_areRetried_untilTheyRecover() = runBlocking {
        val script = Script(status(500), status(503), ok())
        assertEquals(mapOf("ok" to true), client(script).fetch())
        assertEquals(3, script.requests.get())
    }

    @Test
    fun persistentServerError_givesUp_afterMaxRetries_withATypedException() = runBlocking {
        val script = Script(status(503))
        try {
            client(script).fetch()
            fail("expected ApiException.ServerError")
        } catch (e: ApiException.ServerError) {
            assertEquals(503, e.statusCode)
        }
        assertEquals("1 attempt + 2 retries", 3, script.requests.get())
    }

    @Test
    fun shortRetryAfter_isHonoured() = runBlocking {
        val script = Script(status(429, HttpHeaders.RetryAfter to "1"), ok())
        val started = System.currentTimeMillis()
        client(script).fetch()
        val elapsed = System.currentTimeMillis() - started
        assertTrue("waited the 1 s the server asked for (took $elapsed ms)", elapsed >= 900)
        assertEquals(2, script.requests.get())
    }

    @Test
    fun longRetryAfter_isNotWaitedFor_itSurfacesAsRateLimited() = runBlocking {
        val script = Script(status(429, HttpHeaders.RetryAfter to "120"), ok())
        try {
            client(script).fetch()
            fail("expected ApiException.RateLimited")
        } catch (e: ApiException.RateLimited) {
            assertEquals(120L, e.retryAfterSeconds)
            assertEquals(429, e.statusCode)
        }
        assertEquals("no point retrying a request that would hang for 2 minutes", 1, script.requests.get())
    }

    @Test
    fun rateLimitWithoutRetryAfter_hasNullRetryAfter() = runBlocking {
        try {
            client(Script(status(429)), RetryPolicy(maxRetries = 0)).fetch()
            fail("expected ApiException.RateLimited")
        } catch (e: ApiException.RateLimited) {
            assertNull(e.retryAfterSeconds)
        }
    }

    @Test
    fun notFound_isNotRetried() = runBlocking {
        val script = Script(status(404))
        try {
            client(script).fetch()
            fail("expected ApiException.NotFound")
        } catch (e: ApiException.NotFound) {
            assertEquals(404, e.statusCode)
        }
        assertEquals(1, script.requests.get())
    }

    @Test
    fun forbidden_isNotRetried_andIsAccessDenied() = runBlocking {
        val script = Script(status(403))
        try {
            client(script).fetch()
            fail("expected ApiException.AccessDenied")
        } catch (e: ApiException.AccessDenied) {
            assertEquals(403, e.statusCode)
        }
        assertEquals(1, script.requests.get())
    }

    @Test
    fun apiException_isAnIOException_soGenericNetworkHandlersStillWork() {
        val e: Exception = ApiException.RateLimited(5)
        assertTrue(e is IOException)
    }

    @Test
    fun transientIoErrors_areRetried() = runBlocking {
        val attempts = AtomicInteger()
        val client = HttpClient(
            MockEngine {
                if (attempts.getAndIncrement() < 2) throw IOException("connection reset")
                respond("""{"ok":true}""", HttpStatusCode.OK, jsonHeaders)
            }
        ) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 2, baseDelayMs = 1)) }

        assertEquals(mapOf("ok" to true), client.fetch())
        assertEquals(3, attempts.get())
    }
}
