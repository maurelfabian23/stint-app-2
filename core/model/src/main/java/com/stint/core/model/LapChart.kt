package com.stint.core.model

/** Raw lap-by-lap data of one race, as published. */
data class RaceLapData(
    /** driverId -> position at the end of lap 1, 2, … (as many laps as the driver completed). */
    val positions: Map<String, List<Int>>,
    /** driverId -> laps on which they made a pit stop. */
    val pitLaps: Map<String, List<Int>>
)

/** Position of every driver, lap by lap, ready to be drawn. */
data class LapChart(
    val totalLaps: Int,
    /** In finishing order. Drivers who did not take the start are not included. */
    val drivers: List<LapChartDriver>
)

data class LapChartDriver(
    val driverId: String,
    val code: String,
    val number: String,
    val constructorId: String,
    val constructorName: String,
    /** Starting grid slot; `null` for a pit-lane start. */
    val grid: Int?,
    /** Where the line starts: the grid slot, or behind the last grid slot for a pit-lane start. */
    val startPosition: Int,
    /** Position at the end of each completed lap. */
    val positions: List<Int>,
    val pitLaps: List<Int>,
    val finalPosition: Int,
    /** Still running at the chequered flag. */
    val finished: Boolean,
    val status: String
) {
    /** Grid slot minus classified position; `null` when there is no grid slot to compare with. */
    val positionsGained: Int? get() = grid?.let { it - finalPosition }
}
