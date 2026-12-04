package com.stint.core.data.repository

import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceLapData

private fun PastRaceResult.finishedTheRace(): Boolean =
    status.equals("Finished", ignoreCase = true) || status.equals("Lapped", ignoreCase = true) ||
        status.startsWith("+")

/**
 * Joins the classification (grid, final position, status) with the lap-by-lap data. `null` when
 * there are no laps to draw.
 */
internal fun buildLapChart(race: PastRace, laps: RaceLapData): LapChart? {
    val totalLaps = laps.positions.values.maxOfOrNull { it.size } ?: 0
    if (totalLaps == 0) return null

    val starters = race.results.filter { !it.didNotStart || !laps.positions[it.driverId].isNullOrEmpty() }
    // Pit-lane starters line up behind the grid, in the order they completed the first lap.
    val lastGridSlot = starters.maxOfOrNull { it.grid } ?: 0
    val pitLaneOrder = starters
        .filter { it.grid <= 0 }
        .sortedBy { laps.positions[it.driverId]?.firstOrNull() ?: Int.MAX_VALUE }
        .map { it.driverId }

    val drivers = starters.sortedBy { it.position }.map { result ->
        val grid = result.grid.takeIf { it > 0 }
        LapChartDriver(
            driverId = result.driverId,
            code = result.driverCode,
            number = result.permanentNumber,
            constructorId = result.constructorId,
            constructorName = result.constructorName,
            grid = grid,
            startPosition = grid ?: (lastGridSlot + 1 + pitLaneOrder.indexOf(result.driverId)),
            positions = laps.positions[result.driverId].orEmpty(),
            pitLaps = laps.pitLaps[result.driverId].orEmpty(),
            finalPosition = result.position,
            finished = result.finishedTheRace(),
            status = result.status
        )
    }
    return LapChart(totalLaps, drivers)
}

/** Whether the winner's laps are all there: only then is the data worth keeping forever. */
internal fun RaceLapData.isCompleteFor(race: PastRace): Boolean {
    val winner = race.winner ?: return false
    return winner.laps > 0 && positions[winner.driverId]?.size == winner.laps
}
