package com.stint.core.data.repository

import com.stint.core.model.SessionResultRow
import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1SessionResultDto
import java.util.Locale

/**
 * Official practice classification -> rows. P1 shows its lap time and the rest their gap; drivers
 * without a time go last. Missing values stay empty / [SessionResultRow.NO_TIME], never invented.
 */
internal fun mapOpenF1PracticeResults(
    results: List<OpenF1SessionResultDto>,
    drivers: List<OpenF1DriverDto>,
    constructorIdOf: (String?) -> String
): List<SessionResultRow> {
    val driversByNumber = drivers.associateBy { it.driver_number }
    val ordered = results
        .filter { it.driver_number != null }
        .sortedWith(
            compareBy<OpenF1SessionResultDto> { it.position ?: Int.MAX_VALUE }
                .thenBy { it.duration ?: Float.MAX_VALUE }
        )
    val fastest = ordered.mapNotNull { it.duration }.minOrNull()

    return ordered.mapIndexed { index, result ->
        val number = result.driver_number!!
        val driver = driversByNumber[number]
        val duration = result.duration
        val gap = result.gap_to_leader
        val timeOrGap = when {
            duration == null || fastest == null -> SessionResultRow.NO_TIME
            index == 0 -> formatLapTime(duration)
            else -> String.format(Locale.US, "+%.3fs", gap ?: (duration - fastest))
        }
        SessionResultRow(
            position = result.position ?: (index + 1),
            driverNumber = number,
            code = driver?.name_acronym ?: driver?.last_name?.take(3)?.uppercase() ?: "#$number",
            driverName = "${driver?.first_name.orEmpty()} ${driver?.last_name.orEmpty()}".trim(),
            constructorId = constructorIdOf(driver?.team_name),
            constructorName = driver?.team_name.orEmpty(),
            timeOrGap = timeOrGap,
            bestLapTime = duration?.let(::formatLapTime),
            laps = result.number_of_laps ?: 0
        )
    }
}
