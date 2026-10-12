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

    @Test
    fun newModels_integrityAndDefaults() {
        val tyre = TyreInfo(TyreCompound.SOFT, laps = 12, isNew = false)
        assertEquals(TyreCompound.SOFT, tyre.compound)
        assertEquals(12, tyre.laps)
        assertFalse(tyre.isNew)

        val raceControlStatus = RaceControlStatus(
            status = LiveTimingStatus.SAFETY_CAR,
            lapOrTimeString = "VUELTA 15 / 58",
            weather = null,
            activeFlag = "YELLOW",
            isSafetyCarActive = true
        )
        assertEquals(LiveTimingStatus.SAFETY_CAR, raceControlStatus.status)
        assertTrue(raceControlStatus.isSafetyCarActive)
        assertFalse(raceControlStatus.isVirtualSafetyCarActive)

        val schedule = SessionSchedule(
            id = "fp1",
            name = "Práctica Libre 1",
            shortName = "PL1",
            startTime = java.time.Instant.parse("2026-03-27T01:30:00Z"),
            localTimeFormatted = "12:30",
            sessionType = SessionType.PRACTICE
        )
        assertEquals("fp1", schedule.id)
        assertEquals(SessionType.PRACTICE, schedule.sessionType)
        val session = schedule.toSession()
        assertEquals("fp1", session.id)
        assertEquals("Práctica Libre 1", session.name)

        val specs = CircuitSpecs(
            lengthKm = "5.278 km",
            turns = 14,
            drsZones = 4,
            lapRecord = "1:19.813",
            recordDriver = "Ch. Leclerc"
        )
        assertEquals("5.278 km", specs.lengthKm)
        assertEquals(14, specs.turns)
        assertEquals("2024", specs.recordYear)

        val driverTiming: DriverTiming = DriverLiveTiming(
            position = 1,
            driverNumber = 4,
            code = "NOR",
            firstName = "Lando",
            familyName = "Norris",
            constructorId = "mclaren",
            constructorName = "McLaren",
            gapToLeader = "LEADER",
            intervalToAhead = "-",
            lastLapTime = "1:20.000",
            bestLapTime = "1:19.500",
            s1Time = null,
            s2Time = null,
            s3Time = null
        )
        assertEquals("NOR", driverTiming.code)
    }
}
