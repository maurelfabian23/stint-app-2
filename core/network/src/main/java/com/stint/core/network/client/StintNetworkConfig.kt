package com.stint.core.network.client

/**
 * Process-wide network configuration set once from `Application.onCreate`.
 *
 * Temporary service-locator style holder: it goes away when Hilt replaces the manual wiring
 * (phase 4), where these values become injected constructor parameters.
 */
object StintNetworkConfig {

    /** `true` only for debuggable builds: allows the cleartext dev relay on the emulator host. */
    @Volatile
    var allowLocalRelay: Boolean = false

    /** Production relay WebSocket URL (`wss://…`), or `null` when no relay is available. */
    @Volatile
    var relayWsUrl: String? = null

    /** Production relay REST snapshot URL (`https://…`), or `null` when no relay is available. */
    @Volatile
    var relayRestUrl: String? = null
}
