package com.stint.core.network.repository

import com.stint.core.model.SessionResultRow
import com.stint.core.model.TyreCompound
import com.stint.core.network.dto.QualifyingResultItemDto
import java.util.Locale

/**
 * Parses an F1 lap time ("1:30.123", "1:02:03.456" or "58.123") into seconds, or null if malformed.
 */
internal fun parseLapSeconds(time: String?): Double? {
    if (time.isNullOrBlank()) return null
    val parts = time.trim().split(":")
    if (parts.size > 3) return null
    var total = 0.0
    for (part in parts) {
        total = total * 60.0 + (part.toDoubleOrNull() ?: return null)
    }
    return total
}

/**
 * Maps official Jolpica qualifying results to classification rows.
 *
 * The classification order is the official FIA one (`position`), never recomputed from lap times:
 * Q3 times decide P1-P10, Q2 times P11-P15/16 and Q1 times the rest, so a quick Q2 lap can be
 * faster than a slow Q3 lap without that driver moving up.
 *
 * Every driver is shown with the best time of the LAST session they took part in, and the gap is
 * measured against the fastest time of that SAME session. Pole shows its lap time. This keeps the
 * column in one format and prevents negative or meaningless gaps (e.g. a Q1 time vs. a Q3 pole).
 */
internal fun mapJolpicaQualifying(items: List<QualifyingResultItemDto>): List<SessionResultRow> {
    if (items.isEmpty()) return emptyList()

    fun lastPhase(item: QualifyingResultItemDto): Int = when {
        !item.Q3.isNullOrBlank() -> 3
        !item.Q2.isNullOrBlank() -> 2
        !item.Q1.isNullOrBlank() -> 1
        else -> 0
    }

    fun lastTime(item: QualifyingResultItemDto): String? = when (lastPhase(item)) {
        3 -> item.Q3
        2 -> item.Q2
        1 -> item.Q1
        else -> null
    }?.takeIf { it.isNotBlank() }

    val fastestByPhase: Map<Int, Double> = items
        .mapNotNull { item ->
            parseLapSeconds(lastTime(item))?.let { seconds -> lastPhase(item) to seconds }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, times) -> times.min() }

    return items
        .mapIndexed { index, item -> (item.position?.toIntOrNull() ?: (index + 1)) to item }
        .sortedBy { it.first }
        .map { (position, item) ->
            val phase = lastPhase(item)
            val bestLap = lastTime(item)
            val seconds = parseLapSeconds(bestLap)
            val fastest = fastestByPhase[phase]

            val timeOrGap = when {
                bestLap == null -> "SIN TIEMPO"
                position == 1 -> bestLap
                seconds != null && fastest != null ->
                    String.format(Locale.US, "+%.3fs", (seconds - fastest).coerceAtLeast(0.0))
                else -> bestLap
            }

            SessionResultRow(
                position = position,
                driverNumber = item.number?.toIntOrNull()
                    ?: item.Driver?.permanentNumber?.toIntOrNull()
                    ?: position,
                code = item.Driver?.code ?: item.Driver?.familyName?.take(3)?.uppercase() ?: "DRV",
                driverName = "${item.Driver?.givenName.orEmpty()} ${item.Driver?.familyName.orEmpty()}".trim(),
                constructorId = item.Constructor?.constructorId.orEmpty(),
                constructorName = item.Constructor?.name.orEmpty(),
                timeOrGap = timeOrGap,
                bestLapTime = bestLap,
                // Lap counts are not provided by the API; placeholder kept until phase 3 removes it.
                laps = when (phase) { 3 -> 18; 2 -> 13; 1 -> 7; else -> 2 },
                tyreCompound = TyreCompound.SOFT
            )
        }
}
