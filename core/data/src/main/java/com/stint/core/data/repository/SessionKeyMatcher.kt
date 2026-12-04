package com.stint.core.data.repository

import com.stint.core.common.time.TimeUtils
import com.stint.core.model.Session
import com.stint.core.network.dto.OpenF1SessionDto
import java.time.Duration

/** Names OpenF1 gives to each calendar session id. */
private val OPENF1_SESSION_NAMES = mapOf(
    "fp1" to setOf("Practice 1"),
    "fp2" to setOf("Practice 2"),
    "fp3" to setOf("Practice 3"),
    "sq" to setOf("Sprint Qualifying", "Sprint Shootout"),
    "sprint" to setOf("Sprint"),
    "qualy" to setOf("Qualifying"),
    "race" to setOf("Race")
)

/** Wider than any rescheduling inside a weekend, much narrower than the gap between two weekends. */
private val MAX_SCHEDULE_DRIFT: Duration = Duration.ofDays(2)

/**
 * OpenF1 session key of each calendar session: same kind of session, closest in time. Matching by
 * start time alone is not enough: a race brought forward three hours (Miami 2026) would be missed.
 */
internal fun matchSessionKeys(sessions: List<Session>, openF1: List<OpenF1SessionDto>): Map<String, Long> =
    sessions.mapNotNull { session ->
        val start = session.startTime ?: return@mapNotNull null
        val names = OPENF1_SESSION_NAMES[session.id] ?: return@mapNotNull null
        openF1
            .filter { !it.is_cancelled && it.session_name in names }
            .mapNotNull { candidate ->
                val candidateStart = TimeUtils.parseIsoInstant(candidate.date_start) ?: return@mapNotNull null
                candidate.session_key to Duration.between(start, candidateStart).abs()
            }
            .filter { (_, drift) -> drift <= MAX_SCHEDULE_DRIFT }
            .minByOrNull { (_, drift) -> drift }
            ?.let { (key, _) -> session.id to key }
    }.toMap()
