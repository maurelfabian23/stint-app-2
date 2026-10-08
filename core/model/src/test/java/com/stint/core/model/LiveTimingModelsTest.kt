package com.stint.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTimingModelsTest {

    @Test
    fun enums_valuesArePresent() {
        assertEquals(6, LiveTimingStatus.values().size)
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.GREEN))
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.YELLOW_SECTOR))
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.SAFETY_CAR))
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.VIRTUAL_SAFETY_CAR))
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.RED))
        assertTrue(LiveTimingStatus.values().contains(LiveTimingStatus.CHEQUERED))

        assertEquals(4, SectorColor.values().size)
        assertTrue(SectorColor.values().contains(SectorColor.PURPLE))
        assertTrue(SectorColor.values().contains(SectorColor.GREEN))
        assertTrue(SectorColor.values().contains(SectorColor.YELLOW))
        assertTrue(SectorColor.values().contains(SectorColor.INACTIVE))

        assertEquals(6, TyreCompound.values().size)
        assertTrue(TyreCompound.values().contains(TyreCompound.SOFT))
        assertTrue(TyreCompound.values().contains(TyreCompound.MEDIUM))
        assertTrue(TyreCompound.values().contains(TyreCompound.HARD))
        assertTrue(TyreCompound.values().contains(TyreCompound.INTERMEDIATE))
        assertTrue(TyreCompound.values().contains(TyreCompound.WET))
        assertTrue(TyreCompound.values().contains(TyreCompound.UNKNOWN))
    }

    @Test
    fun driverLiveTiming_defaultsAndFullName_areCorrect() {
        val timing = DriverLiveTiming(
            position = 1,
            positionDiff = 0,
            driverNumber = 4,
            code = "NOR",
            firstName = "Lando",
            familyName = "Norris",
            constructorId = "mclaren",
            constructorName = "McLaren",
            gapToLeader = "LEADER",
            intervalToAhead = "-",
            lastLapTime = "1:20.145",
            bestLapTime = "1:19.821",
            s1Time = "23.410",
            s2Time = "28.112",
            s3Time = "28.323"
        )

        assertEquals("Lando Norris", timing.fullName)
        assertEquals(SectorColor.INACTIVE, timing.s1Color)
        assertEquals(SectorColor.INACTIVE, timing.s2Color)
        assertEquals(SectorColor.INACTIVE, timing.s3Color)
        assertEquals(TyreCompound.UNKNOWN, timing.tyreCompound)
        assertEquals(0, timing.tyreLaps)
        assertFalse(timing.inPit)
        assertFalse(timing.isOut)
        assertFalse(timing.isDnf)
        assertEquals(0, timing.currentLap)
        assertNull(timing.telemetry)
    }

    @Test
    fun carPositionPoint_normalizationDefaults() {
        val point = CarPositionPoint(
            driverNumber = 16,
            x = 100f,
            y = 200f,
            z = 0f
        )
        assertEquals(16, point.driverNumber)
        assertEquals(100f, point.x)
        assertEquals(200f, point.y)
        assertEquals(0f, point.z)
        assertEquals(0f, point.normalizedX)
        assertEquals(0f, point.normalizedY)
    }

    @Test
    fun liveSessionData_aggregateIntegrity() {
        val weather = TrackWeather(
            airTemp = 25.0f,
            trackTemp = 39.0f,
            humidity = 40.0f,
            rainfall = false,
            windSpeed = 2.5f
        )
        val sessionData = LiveSessionData(
            sessionKey = 9999L,
            sessionName = "Gran Premio (Carrera)",
            raceStatus = LiveTimingStatus.GREEN,
            lapOrTimeString = "VUELTA 10 / 57",
            weather = weather,
            drivers = emptyList(),
            carPositions = emptyMap(),
            raceControl = emptyList()
        )

        assertEquals(9999L, sessionData.sessionKey)
        assertEquals("Gran Premio (Carrera)", sessionData.sessionName)
        assertEquals(LiveTimingStatus.GREEN, sessionData.raceStatus)
        assertNotNull(sessionData.weather)
        assertEquals(false, sessionData.weather?.rainfall)
    }
}
