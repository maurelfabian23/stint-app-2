package com.stint.core.designsystem.component

import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import kotlin.math.abs

/** Position of [driver] at [lap] (0 = the start); `null` once they stopped running. */
internal fun positionAt(driver: LapChartDriver, lap: Int): Int? =
    if (lap == 0) driver.startPosition else driver.positions.getOrNull(lap - 1)

/** Rows of the chart: the lowest position anyone ever held. */
internal fun rowCount(chart: LapChart): Int =
    chart.drivers.maxOfOrNull { driver -> maxOf(driver.startPosition, driver.positions.maxOrNull() ?: 0) } ?: 0

/** Team-mates share a colour: every driver but the best placed of each team is drawn dashed. */
internal fun dashedDriverIds(chart: LapChart): Set<String> =
    chart.drivers
        .groupBy { it.constructorId }
        .values
        .flatMap { team -> team.sortedBy { it.finalPosition }.drop(1) }
        .map { it.driverId }
        .toSet()

/**
 * Driver whose line passes closest to a tap at [lap] and vertical [position] (in position units,
 * e.g. 3.4 is a little below P3); `null` when no line is within one row.
 */
internal fun nearestDriver(chart: LapChart, lap: Int, position: Float): String? =
    chart.drivers
        .mapNotNull { driver -> positionAt(driver, lap)?.let { driver.driverId to abs(it - position) } }
        .filter { (_, distance) -> distance <= 1f }
        .minByOrNull { (_, distance) -> distance }
        ?.first
