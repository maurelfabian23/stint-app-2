package com.stint.core.data.repository

import com.stint.core.model.SessionResultRow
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

/** One driver's qualifying outcome, whatever the data source: official position + best lap per session. */
internal data class QualifyingEntry(
    val position: Int,
    val driverNumber: Int,
    val code: String,
    val driverName: String,
    val constructorId: String,
    val constructorName: String,
    val q1: String?,
    val q2: String?,
    val q3: String?
)

/**
 * Turns qualifying entries into classification rows (shared by Jolpica and OpenF1).
 *
 * The classification order is the official FIA one (`position`), never recomputed from lap times:
 * Q3 times decide P1-P10, Q2 times P11-P15/16 and Q1 times the rest, so a quick Q2 lap can be
 * faster than a slow Q3 lap without that driver moving up.
 *
 * Every driver is shown with the best time of the LAST session they took part in, and the gap is
 * measured against the fastest time of that SAME session. Pole shows its lap time. This keeps the
 * column in one format and prevents negative or meaningless gaps (e.g. a Q1 time vs. a Q3 pole).
 */
internal fun buildQualifyingRows(entries: List<QualifyingEntry>): List<SessionResultRow> {
    if (entries.isEmpty()) return emptyList()

    fun lastPhase(e: QualifyingEntry): Int = when {
        !e.q3.isNullOrBlank() -> 3
        !e.q2.isNullOrBlank() -> 2
        !e.q1.isNullOrBlank() -> 1
        else -> 0
    }

    fun lastTime(e: QualifyingEntry): String? = when (lastPhase(e)) {
        3 -> e.q3
        2 -> e.q2
        1 -> e.q1
        else -> null
    }?.takeIf { it.isNotBlank() }

    val fastestByPhase: Map<Int, Double> = entries
        .mapNotNull { e -> parseLapSeconds(lastTime(e))?.let { seconds -> lastPhase(e) to seconds } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, times) -> times.min() }

    return entries
        .sortedBy { it.position }
        .map { e ->
            val phase = lastPhase(e)
            val bestLap = lastTime(e)
            val seconds = parseLapSeconds(bestLap)
            val fastest = fastestByPhase[phase]

            val timeOrGap = when {
                bestLap == null -> SessionResultRow.NO_TIME
                e.position == 1 -> bestLap
                seconds != null && fastest != null ->
                    String.format(Locale.US, "+%.3fs", (seconds - fastest).coerceAtLeast(0.0))
                else -> bestLap
            }

            SessionResultRow(
                position = e.position,
                driverNumber = e.driverNumber,
                code = e.code,
                driverName = e.driverName,
                constructorId = e.constructorId,
                constructorName = e.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = bestLap,
                // The qualifying APIs provide neither lap count nor tyres: 0 = unknown, null = unknown.
                laps = 0,
                tyreCompound = null,
                q1 = e.q1,
                q2 = e.q2,
                q3 = e.q3
            )
        }
}

/** Maps official Jolpica qualifying results (Q1/Q2/Q3 strings per driver) to classification rows. */
internal fun mapJolpicaQualifying(items: List<QualifyingResultItemDto>): List<SessionResultRow> =
    buildQualifyingRows(
        items.mapIndexed { index, item ->
            val position = item.position?.toIntOrNull() ?: (index + 1)
            QualifyingEntry(
                position = position,
                driverNumber = item.number?.toIntOrNull() ?: item.Driver?.permanentNumber?.toIntOrNull() ?: position,
                code = item.Driver?.code ?: item.Driver?.familyName?.take(3)?.uppercase() ?: "DRV",
                driverName = "${item.Driver?.givenName.orEmpty()} ${item.Driver?.familyName.orEmpty()}".trim(),
                constructorId = item.Constructor?.constructorId.orEmpty(),
                constructorName = item.Constructor?.name.orEmpty(),
                q1 = item.Q1?.takeIf { it.isNotBlank() },
                q2 = item.Q2?.takeIf { it.isNotBlank() },
                q3 = item.Q3?.takeIf { it.isNotBlank() }
            )
        }
    )
