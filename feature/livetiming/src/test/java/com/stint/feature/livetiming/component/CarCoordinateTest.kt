package com.stint.feature.livetiming.component

import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CircuitOutline
import com.stint.core.model.CircuitPoint
import com.stint.core.model.CircuitTransform
import com.stint.core.model.DriverLiveTiming
import org.junit.Assert.assertEquals
import org.junit.Test

class CarCoordinateTest {

    private val circuit = CircuitOutline(
        circuitId = "test", width = 100f, height = 100f,
        points = List(100) { CircuitPoint(it.toFloat(), 0f) },
        sectorStarts = emptyList(), sourceSeason = 2026,
        transform = CircuitTransform(angle = 0f, minX = 1000f, maxY = 2000f, scale = 0.1f)
    )

    private fun driver(position: Int) = DriverLiveTiming(
        position = position, driverNumber = 1, code = "AAA", firstName = "A", familyName = "A",
        constructorId = "c", constructorName = "C", gapToLeader = null, intervalToAhead = null,
        lastLapTime = null, bestLapTime = null, s1Time = null, s2Time = null, s3Time = null
    )

    @Test
    fun feedCoordinates_arePlacedWithTheOutlineTransform() {
        val car = CarPositionPoint(driverNumber = 1, x = 1500f, y = 1700f, z = 0f)

        assertEquals(CircuitPoint(50f, 30f), calculateTargetCoordinate(driver(1), car, circuit))
    }

    @Test
    fun withoutCoordinates_theCarsFollowRaceOrderBehindTheLine() {
        assertEquals(CircuitPoint(0f, 0f), calculateTargetCoordinate(driver(1), null, circuit))
        assertEquals(CircuitPoint(95f, 0f), calculateTargetCoordinate(driver(2), null, circuit))
    }
}
