package com.stint.core.model

/** A Grand Prix whose race has already started, with its winner once results are published. */
data class RaceWeekendSummary(
    val grandPrix: GrandPrix,
    /** `null` while there are no official results: the UI says so instead of guessing. */
    val winner: PastRaceResult? = null
) {
    val round: Int get() = grandPrix.round.toIntOrNull() ?: 0
    val isSprintWeekend: Boolean get() = grandPrix.sessions.any { it.id == "sprint" }
}
