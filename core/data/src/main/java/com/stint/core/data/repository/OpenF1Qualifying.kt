package com.stint.core.data.repository

import com.stint.core.common.time.TimeUtils
import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1LapDto
import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.OpenF1RaceControlDto
import java.time.Instant
import java.util.Locale

/** Time span of one qualifying part (Q1/Q2/Q3), as announced by race control. */
internal data class PhaseWindow(val start: Instant, val end: Instant) {
    operator fun contains(instant: Instant): Boolean = !instant.isBefore(start) && !instant.isAfter(end)
}

/**
 * Q1/Q2/Q3 windows from race control. OpenF1 tags every message with `qualifying_phase` (1, 2, 3):
 * a phase starts with its first "SESSION STARTED" and ends with "SESSION FINISHED" / the chequered
 * flag. A red-flagged phase shows STARTED, ABORTED, STARTED, FINISHED: the window spans all of it.
 *
 * This replaces guessing the cut-offs from the drivers' final positions, which fails whenever the
 * grid is not 22 cars or a car does not set a time.
 */
internal fun qualifyingPhaseWindows(raceControl: List<OpenF1RaceControlDto>): Map<Int, PhaseWindow> {
    val byPhase = raceControl.groupBy { it.qualifying_phase }
    val secondStart = byPhase[2].orEmpty().mapNotNull { it.date?.let(TimeUtils::parseIsoInstant) }.minOrNull()
    // Some sessions (Miami 2026) leave the messages of the first part untagged: those sent before
    // the second part began belong to it.
    val firstPart = byPhase[1] ?: byPhase[null].orEmpty().filter { event ->
        val time = event.date?.let(TimeUtils::parseIsoInstant)
        secondStart != null && time != null && time < secondStart
    }
    return (1..3).mapNotNull { phase ->
        val events = if (phase == 1) firstPart else byPhase[phase].orEmpty()
        fun times(predicate: (OpenF1RaceControlDto) -> Boolean) = events.filter(predicate)
            .mapNotNull { e -> e.date?.let { TimeUtils.parseIsoInstant(it) } }

        val start = times { it.category == "SessionStatus" && it.message?.startsWith("SESSION STARTED") == true }
            .minOrNull() ?: return@mapNotNull null
        val end = times {
            (it.category == "SessionStatus" && it.message?.startsWith("SESSION FINISHED") == true) ||
                it.flag.equals("CHEQUERED", ignoreCase = true)
        }.maxOrNull() ?: Instant.MAX
        phase to PhaseWindow(start, end)
    }.toMap()
}

/** Laps cancelled by the stewards (e.g. track limits): they must not count as a driver's best lap. */
internal class DeletedLaps(
    /** (car number, lap time in milliseconds) for messages like "CAR 18 (STR) TIME 1:33.575 DELETED". */
    private val byTime: Set<Pair<Int, Long>>,
    /** (car number, lap number) for messages like "CAR 1 (VER) LAP DELETED ... LAP 3 19:06:32". */
    private val byLapNumber: Set<Pair<Int, Int>>
) {
    fun contains(driverNumber: Int, lap: OpenF1LapDto): Boolean {
        val millis = lap.lap_duration?.let { Math.round(it * 1000f).toLong() }
        return (millis != null && (driverNumber to millis) in byTime) ||
            (lap.lap_number != null && (driverNumber to lap.lap_number) in byLapNumber)
    }
}

private val CAR = Regex("""CAR (\d+) \(""")
private val DELETED_TIME = Regex("""TIME (\d+):(\d{2})\.(\d{3}) DELETED""")
private val DELETED_LAP_NUMBER = Regex("""LAP DELETED.*?LAP (\d+) \d{2}:\d{2}:\d{2}""")

internal fun parseDeletedLaps(raceControl: List<OpenF1RaceControlDto>): DeletedLaps {
    val byTime = mutableSetOf<Pair<Int, Long>>()
    val byLap = mutableSetOf<Pair<Int, Int>>()
    for (event in raceControl) {
        val message = event.message ?: continue
        if ("DELETED" !in message) continue
        val car = CAR.find(message)?.groupValues?.get(1)?.toIntOrNull() ?: continue
        DELETED_TIME.find(message)?.let { m ->
            val (min, sec, ms) = m.destructured
            byTime += car to (min.toLong() * 60_000L + sec.toLong() * 1_000L + ms.toLong())
        }
        DELETED_LAP_NUMBER.find(message)?.groupValues?.get(1)?.toIntOrNull()?.let { byLap += car to it }
    }
    return DeletedLaps(byTime, byLap)
}

internal fun formatLapTime(seconds: Float): String {
    val totalMillis = Math.round(seconds * 1000f)
    val totalSec = totalMillis / 1000
    return String.format(Locale.US, "%d:%02d.%03d", totalSec / 60, totalSec % 60, totalMillis % 1000)
}

/**
 * One [QualifyingEntry] per driver: official final position + best VALID lap of each part.
 *
 * - Part windows come from race control; without them every lap counts as a single part.
 * - A lap belongs to the part during which it STARTED (a lap begun before the chequered flag counts).
 * - Pit-out laps, cancelled laps and implausibly short durations are ignored.
 */
internal fun openF1QualifyingEntries(
    drivers: List<OpenF1DriverDto>,
    positions: List<OpenF1PositionDto>,
    laps: List<OpenF1LapDto>,
    raceControl: List<OpenF1RaceControlDto>,
    constructorIdOf: (String?) -> String
): List<QualifyingEntry> {
    val windows = qualifyingPhaseWindows(raceControl).ifEmpty { mapOf(1 to PhaseWindow(Instant.MIN, Instant.MAX)) }
    val deleted = parseDeletedLaps(raceControl)
    val finalPosition = positions
        .filter { it.driver_number != null && it.position != null }
        .groupBy { it.driver_number!! }
        .mapValues { (_, list) -> list.last().position!! }
    val lapsByDriver = laps.filter { it.driver_number != null }.groupBy { it.driver_number!! }

    fun bestLap(driverNumber: Int, window: PhaseWindow): Float? =
        lapsByDriver[driverNumber].orEmpty()
            .filter { lap ->
                val duration = lap.lap_duration ?: return@filter false
                val started = lap.date_start?.let { TimeUtils.parseIsoInstant(it) } ?: return@filter false
                duration > MIN_VALID_LAP_SECONDS &&
                    lap.is_pit_out_lap != true &&
                    started in window &&
                    !deleted.contains(driverNumber, lap)
            }
            .minOfOrNull { it.lap_duration!! }

    val unique = drivers.filter { it.driver_number != null }.distinctBy { it.driver_number }
    val entries = unique.map { d ->
        val number = d.driver_number!!
        fun phaseTime(phase: Int) = windows[phase]?.let { bestLap(number, it) }?.let(::formatLapTime)
        QualifyingEntry(
            position = finalPosition[number] ?: Int.MAX_VALUE,
            driverNumber = number,
            code = d.name_acronym ?: d.last_name?.take(3)?.uppercase() ?: "DRV",
            driverName = "${d.first_name.orEmpty()} ${d.last_name.orEmpty()}".trim(),
            constructorId = constructorIdOf(d.team_name),
            constructorName = d.team_name.orEmpty(),
            q1 = phaseTime(1),
            q2 = phaseTime(2),
            q3 = phaseTime(3)
        )
    }

    // Without official positions (rare) fall back to ranking by best lap, then number the cars 1..N.
    return if (finalPosition.isEmpty()) {
        entries.sortedBy { e -> parseLapSeconds(e.q3 ?: e.q2 ?: e.q1) ?: Double.MAX_VALUE }
            .mapIndexed { index, e -> e.copy(position = index + 1) }
    } else {
        // Drivers missing from /position go after the classified ones, keeping a stable 1..N order.
        entries.sortedBy { it.position }.let { sorted ->
            val maxKnown = finalPosition.values.maxOrNull() ?: 0
            var next = maxKnown + 1
            sorted.map { e -> if (e.position == Int.MAX_VALUE) e.copy(position = next++) else e }
        }
    }
}

/** Shorter than this cannot be a real lap (sensor glitches, aborted laps). */
private const val MIN_VALID_LAP_SECONDS = 40f
