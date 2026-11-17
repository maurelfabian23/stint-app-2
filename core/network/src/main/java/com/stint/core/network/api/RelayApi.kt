package com.stint.core.network.api

import com.stint.core.network.dto.RelayLiveSessionDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicLong

/**
 * Optional live-timing relay (WebSocket stream + REST snapshot). Pure transport: it parses frames
 * into [RelayLiveSessionDto]; reconnection/backoff policy belongs to the repository.
 */
class RelayApi(private val client: HttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /** One-shot REST snapshot. Throws on network or parsing errors. */
    suspend fun snapshot(url: String): RelayLiveSessionDto = client.get(url).body()

    /**
     * Opens the WebSocket at [url] and delivers every parsed payload to [onData] until the socket
     * closes (returns normally) or fails (throws).
     *
     * A watchdog closes the socket if nothing arrives for [silenceTimeoutMs], so the caller can
     * reconnect. Frames that cannot be parsed are ignored. Cancelling the caller closes the socket.
     */
    suspend fun streamLiveSession(
        url: String,
        silenceTimeoutMs: Long = 6_000L,
        onConnected: () -> Unit,
        onData: (RelayLiveSessionDto) -> Unit
    ) {
        client.webSocket(urlString = url) {
            val lastReceived = AtomicLong(System.currentTimeMillis())
            onConnected()

            val watchdog = launch {
                while (isActive) {
                    delay(WATCHDOG_INTERVAL_MS)
                    if (System.currentTimeMillis() - lastReceived.get() > silenceTimeoutMs) {
                        try {
                            close(CloseReason(CloseReason.Codes.GOING_AWAY, "Watchdog heartbeat timeout"))
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            // Session already closed
                        }
                        break
                    }
                }
            }

            try {
                for (frame in incoming) {
                    if (frame is Frame.Text) {
                        lastReceived.set(System.currentTimeMillis())
                        val dto = try {
                            json.decodeFromString<RelayLiveSessionDto>(frame.readText())
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            null // partial or unparseable heartbeat frame
                        }
                        if (dto != null) onData(dto)
                    }
                }
            } finally {
                watchdog.cancel()
            }
        }
    }

    private companion object {
        const val WATCHDOG_INTERVAL_MS = 2_000L
    }
}
