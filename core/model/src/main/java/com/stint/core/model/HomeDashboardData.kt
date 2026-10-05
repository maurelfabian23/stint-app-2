package com.stint.core.model

import java.time.Instant

data class HomeDashboardData(
    val nextGp: GrandPrix?,
    val activeOrNextSession: Session?,
    val targetSessionTime: Instant?,
    val isGpLive: Boolean = false,
    val driverLeader: DriverStanding?,
    val constructorLeader: ConstructorStanding?,
    val lastRaceName: String?,
    val lastRaceWinner: RaceResult?,
    val lastRacePodium: List<RaceResult> = emptyList()
)
