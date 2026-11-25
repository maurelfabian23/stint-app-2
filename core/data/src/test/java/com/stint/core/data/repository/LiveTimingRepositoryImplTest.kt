package com.stint.core.data.repository

import com.stint.core.model.RealtimeConnectionState
import com.stint.core.model.SessionResultRow
import com.stint.core.model.TeamRadioClip
import com.stint.core.network.api.RelayApi
import com.stint.core.network.client.RetryPolicy
import com.stint.core.network.client.StintHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * [LiveTimingRepositoryImpl]: relay REST snapshot first, the [F1Repository] (OpenF1) as fallback,
 * and the connection state exposed to the UI. The relay is faked with a [MockEngine]; the
 * WebSocket is not mocked, so a configured `ws` URL simply fails to connect (the "relay down" case).
 */
class LiveTimingRepositoryImplTest {

    private val fallback = RecordingF1Repository()
    private val restHits = AtomicInteger(0)

    private fun relayJson(sessionKey: Long, withTelemetry: Boolean = false) = """{
        "session_key": $sessionKey,
        "session_name": "Relay Race",
        "race_status": "SC",
        "session_type": "Qualifying",
        "current_lap": 7,
        "total_laps": 57,
        "drivers": [
          {"position":1,"driver_number":4,"code":"NOR","gap_to_leader":"LEADER"
           ${if (withTelemetry) ""","speed":310,"rpm":11000,"gear":8,"throttle":1.0,"brake":0.0,"drs":true""" else ""}},
          {"position":2,"driver_number":81,"code":"PIA","gap_to_leader":"+0.4"}
        ]
    }"""

    private fun repo(
        restStatus: HttpStatusCode = HttpStatusCode.OK,
        restBody: String = relayJson(sessionKey = 5L),
        ws: String? = null,
        rest: String? = REST_URL
    ): LiveTimingRepositoryImpl {
        val engine = MockEngine {
            restHits.incrementAndGet()
            respond(restBody, restStatus, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = HttpClient(engine) { StintHttpClient.configure(this, RetryPolicy(maxRetries = 0)) }
        return LiveTimingRepositoryImpl(
            relayApi = RelayApi(client),
            fallbackRepository = fallback,
            relayWsUrl = ws,
            relayRestUrl = rest,
            localWsUrls = emptyList(),
            localRestUrls = emptyList()
        )
    }

    @Test
    fun snapshot_comesFromTheRelay_andIsMappedToDomain() = runBlocking {
        val data = repo().getLiveSessionSnapshot(5L)

        assertEquals("Relay Race", data.sessionName)
        assertEquals(listOf(4, 81), data.drivers.map { it.driverNumber })
        assertEquals(7, data.currentLap)
        assertEquals(57, data.totalLaps)
        assertTrue("the fallback must not be touched when the relay answers", fallback.calls.isEmpty())
    }

    @Test
    fun snapshot_isCachedPerSession_andRefetchedForAnotherOne() = runBlocking {
        val repo = repo()

        val first = repo.getLiveSessionSnapshot(5L)
        val again = repo.getLiveSessionSnapshot(5L)
        assertSame("same session => cached snapshot, no second request", first, again)
        assertEquals(1, restHits.get())

        repo.getLiveSessionSnapshot(6L)
        assertEquals("another session must not reuse the cached one", 2, restHits.get())

        repo.getLiveSessionSnapshot(0L) // 0 = "whatever is current"
        assertEquals(2, restHits.get())
    }

    @Test
    fun snapshot_fallsBackToOpenF1_whenTheRelayFails() = runBlocking {
        val data = repo(restStatus = HttpStatusCode.InternalServerError, restBody = "oops").getLiveSessionSnapshot(1L)

        assertEquals("Fallback", data.sessionName)
        assertTrue(fallback.callNames().contains("getLiveSessionData:1"))
    }

    @Test
    fun snapshot_fallsBackToOpenF1_whenNoRelayIsConfigured() = runBlocking {
        val data = repo(rest = null).getLiveSessionSnapshot(1L)

        assertEquals("Fallback", data.sessionName)
        assertEquals("no relay => the REST engine is never called", 0, restHits.get())
    }

    @Test
    fun snapshot_propagatesTheError_whenRelayAndFallbackBothFail() = runBlocking {
        fallback.liveDataError = IllegalStateException("no drivers")
        try {
            repo(restStatus = HttpStatusCode.InternalServerError, restBody = "oops").getLiveSessionSnapshot(1L)
            org.junit.Assert.fail("with no source of data there is nothing honest to show")
        } catch (e: IllegalStateException) {
            assertEquals("no drivers", e.message)
        }
        Unit
    }

    @Test
    fun telemetry_prefersTheLiveStream_andOtherwiseAsksTheFallback() = runBlocking {
        val repo = repo(restBody = relayJson(sessionKey = 5L, withTelemetry = true))
        repo.getLiveSessionSnapshot(5L)

        val live = repo.getDriverTelemetry(5L, 4)
        assertNotNull(live)
        assertEquals(310, live!!.speed)
        assertTrue(fallback.calls.isEmpty())

        // Piastri has no telemetry in the relay frame => OpenF1.
        assertNull(repo.getDriverTelemetry(5L, 81))
        assertEquals(listOf("getDriverTelemetry:5:81"), fallback.callNames())
    }

    @Test
    fun radiosAndResults_areDelegatedToTheFallbackRepository() = runBlocking {
        val repo = repo()
        val clip = TeamRadioClip(driverNumber = 4, audioUrl = "https://x/a.mp3", date = "2026-05-24T10:00:00Z")
        val row = SessionResultRow(
            position = 1, driverNumber = 4, code = "NOR", driverName = "Lando Norris",
            constructorId = "mclaren", constructorName = "McLaren", timeOrGap = "1:30.000",
            bestLapTime = "1:30.000", laps = 57
        )
        fallback.radios = listOf(clip)
        fallback.results = listOf(row)

        assertEquals(listOf(clip), repo.getDriverRadios(5L, 4))
        assertEquals(listOf(row), repo.getSessionResults(5L))
        assertEquals(listOf("getDriverRadios:5:4", "getSessionResults:5"), fallback.callNames())
    }

    @Test
    fun stream_withoutRelayWebSocket_publishesTheInitialSnapshot_andStaysDisconnected() = runBlocking {
        val repo = repo(ws = null)

        repo.startRealtimeStreaming(5L)

        val data = withTimeout(TIMEOUT_MS) { repo.liveSessionDataStream.first() }
        assertEquals("Relay Race", data.sessionName)
        withTimeout(TIMEOUT_MS) { repo.connectionState.first { it == RealtimeConnectionState.DISCONNECTED } }
        repo.stopRealtimeStreaming()
    }

    @Test
    fun stream_withAnUnreachableWebSocket_entersReconnecting_andStopDisconnects() = runBlocking {
        val repo = repo(ws = "wss://relay.invalid/live")

        repo.startRealtimeStreaming(5L)

        withTimeout(TIMEOUT_MS) { repo.connectionState.first { it == RealtimeConnectionState.RECONNECTING } }
        // While the socket is down the REST snapshot keeps the screen populated.
        val data = withTimeout(TIMEOUT_MS) { repo.liveSessionDataStream.first() }
        assertEquals("Relay Race", data.sessionName)

        repo.stopRealtimeStreaming()
        withTimeout(TIMEOUT_MS) { repo.connectionState.first { it == RealtimeConnectionState.DISCONNECTED } }
        Unit
    }

    @Test
    fun startingAgainForTheSameSession_isIdempotent() = runBlocking {
        val repo = repo(ws = "wss://relay.invalid/live")

        repo.startRealtimeStreaming(5L)
        repo.startRealtimeStreaming(5L)
        withTimeout(TIMEOUT_MS) { repo.liveSessionDataStream.first() }

        repo.stopRealtimeStreaming()
        withTimeout(TIMEOUT_MS) { repo.connectionState.first { it == RealtimeConnectionState.DISCONNECTED } }
        Unit
    }

    private companion object {
        const val REST_URL = "https://relay.test/api/standings"
        const val TIMEOUT_MS = 10_000L
    }
}
