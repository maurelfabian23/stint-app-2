package com.stint.core.model

import java.time.Instant

data class Session(
    val id: String,
    val name: String,
    val shortName: String,
    val startTime: Instant?,
    val isCompleted: Boolean = false,
    val isLive: Boolean = false
)

data class GrandPrix(
    val season: String,
    val round: String,
    val raceName: String,
    val circuitId: String,
    val circuitName: String,
    val locality: String,
    val country: String,
    val flagUrl: String? = null,
    val circuitImageUrl: String? = null,
    val raceDate: String,
    val raceTime: String?,
    val raceInstant: Instant?,
    val sessions: List<Session> = emptyList()
)
