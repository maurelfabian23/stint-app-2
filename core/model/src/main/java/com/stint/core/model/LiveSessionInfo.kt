package com.stint.core.model

/**
 * A session of the live-timing provider (e.g. "Qualifying" of a given Grand Prix).
 *
 * Provider-agnostic: the data layer maps the API payload into this, so features never see DTOs.
 * Dates are ISO-8601 strings exactly as the provider sends them (parsed by the caller).
 */
data class LiveSessionInfo(
    val sessionKey: Long,
    val name: String,
    val type: String?,
    val dateStart: String?,
    val dateEnd: String?,
    val isCancelled: Boolean
)
