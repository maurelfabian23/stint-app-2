package com.stint.core.designsystem.component

import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LapChartGeometryTest {

    private fun driver(id: String, team: String, start: Int, final: Int, positions: List<Int>) = LapChartDriver(
        driverId = id, code = id, number = "1", constructorId = team, constructorName = team, grid = start,
        startPosition = start, positions = positions, pitLaps = emptyList(), finalPosition = final,
        finished = true, status = "Finished"
    )

    private val chart = LapChart(
        totalLaps = 3,
        drivers = listOf(
            driver("a", "mercedes", start = 2, final = 1, positions = listOf(1, 1, 1)),
            driver("b", "mercedes", start = 1, final = 2, positions = listOf(2, 2, 2)),
            driver("c", "ferrari", start = 5, final = 3, positions = listOf(3))
        )
    )

    @Test
    fun rows_coverTheLowestPositionAnyoneHeld() = assertEquals(5, rowCount(chart))

    @Test
    fun onlyTheSecondDriverOfATeamIsDashed() = assertEquals(setOf("b"), dashedDriverIds(chart))

    @Test
    fun tap_picksTheClosestLineAtThatLap() {
        assertEquals("b", nearestDriver(chart, lap = 0, position = 1.2f))
        assertEquals("a", nearestDriver(chart, lap = 2, position = 1.2f))
        assertNull("nothing within one row", nearestDriver(chart, lap = 2, position = 4.5f))
        assertNull("c stopped after the first lap", nearestDriver(chart, lap = 3, position = 3.4f))
    }
}
