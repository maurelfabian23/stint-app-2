package com.stint.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PastRaceTest {

    private val sampleResults = listOf(
        PastRaceResult(
            position = 1,
            positionText = "1",
            points = 25f,
            driverId = "russell",
            permanentNumber = "63",
            driverCode = "RUS",
            givenName = "George",
            familyName = "Russell",
            fullName = "George Russell",
            constructorId = "mercedes",
            constructorName = "Mercedes",
            grid = 2,
            laps = 58,
            status = "Finished",
            time = "1:23:06.801",
            fastestLapRank = 2,
            fastestLapTime = "1:20.123"
        ),
        PastRaceResult(
            position = 2,
            positionText = "2",
            points = 19f, // 18 + 1 for fastest lap
            driverId = "leclerc",
            permanentNumber = "16",
            driverCode = "LEC",
            givenName = "Charles",
            familyName = "Leclerc",
            fullName = "Charles Leclerc",
            constructorId = "ferrari",
            constructorName = "Ferrari",
            grid = 1,
            laps = 58,
            status = "Finished",
            time = "+2.451",
            fastestLapRank = 1,
            fastestLapTime = "1:19.852"
        ),
        PastRaceResult(
            position = 3,
            positionText = "3",
            points = 15f,
            driverId = "norris",
            permanentNumber = "4",
            driverCode = "NOR",
            givenName = "Lando",
            familyName = "Norris",
            fullName = "Lando Norris",
            constructorId = "mclaren",
            constructorName = "McLaren",
            grid = 5,
            laps = 58,
            status = "Finished",
            time = "+5.120",
            fastestLapRank = 3,
            fastestLapTime = "1:20.300"
        ),
        PastRaceResult(
            position = 4,
            positionText = "4",
            points = 12f,
            driverId = "piastri",
            permanentNumber = "81",
            driverCode = "PIA",
            givenName = "Oscar",
            familyName = "Piastri",
            fullName = "Oscar Piastri",
            constructorId = "mclaren",
            constructorName = "McLaren",
            grid = 3,
            laps = 58,
            status = "Finished",
            time = "+9.850",
            fastestLapRank = 4,
            fastestLapTime = "1:20.450"
        )
    )

    private val sampleRace = PastRace(
        season = "2026",
        round = 1,
        raceName = "Australian Grand Prix",
        circuitId = "albert_park",
        circuitName = "Albert Park Circuit",
        country = "Australia",
        locality = "Melbourne",
        date = "2026-03-15",
        time = "05:00:00Z",
        resultsCount = 4,
        results = sampleResults
    )

    @Test
    fun pastRace_properties_areAccurate() {
        assertEquals("2026", sampleRace.season)
        assertEquals(1, sampleRace.round)
        assertEquals("Australian Grand Prix", sampleRace.raceName)
        assertEquals(4, sampleRace.results.size)
    }

    @Test
    fun pastRace_winner_returnsP1() {
        val winner = sampleRace.winner
        assertNotNull(winner)
        assertEquals("George Russell", winner?.fullName)
        assertEquals(1, winner?.position)
    }

    @Test
    fun pastRace_podium_returnsTop3() {
        val podium = sampleRace.podium
        assertEquals(3, podium.size)
        assertEquals("RUS", podium[0].driverCode)
        assertEquals("LEC", podium[1].driverCode)
        assertEquals("NOR", podium[2].driverCode)
    }

    @Test
    fun pastRace_fastestLap_returnsRank1Driver() {
        val fl = sampleRace.fastestLap
        assertNotNull(fl)
        assertEquals("LEC", fl?.driverCode)
        assertEquals("1:19.852", fl?.fastestLapTime)
    }

    @Test
    fun pastRaceResult_positionsGained_calculatesCorrectDelta() {
        val p1 = sampleResults[0] // grid 2, pos 1 -> +1
        val p2 = sampleResults[1] // grid 1, pos 2 -> -1
        val p3 = sampleResults[2] // grid 5, pos 3 -> +2

        assertEquals(1, p1.positionsGained)
        assertEquals(-1, p2.positionsGained)
        assertEquals(2, p3.positionsGained)
    }

    @Test
    fun pastRaceResult_toRaceResult_mapsCorrectly() {
        val p1 = sampleResults[0]
        val raceResult = p1.toRaceResult()

        assertEquals(p1.position, raceResult.position)
        assertEquals(p1.points, raceResult.points, 0.001f)
        assertEquals(p1.driverCode, raceResult.code)
        assertEquals(p1.permanentNumber, raceResult.number)
        assertEquals("George Russell", raceResult.fullName)
        assertEquals(p1.constructorId, raceResult.constructorId)
    }

    @Test
    fun pastRaceResult_toSessionResultRow_mapsCorrectly() {
        val p1 = sampleResults[0]
        val sessionRow = p1.toSessionResultRow()

        assertEquals(1, sessionRow.position)
        assertEquals(63, sessionRow.driverNumber)
        assertEquals("RUS", sessionRow.code)
        assertEquals("George Russell", sessionRow.driverName)
        assertEquals("mercedes", sessionRow.constructorId)
        assertEquals("Mercedes", sessionRow.constructorName)
        assertEquals("1:23:06.801", sessionRow.timeOrGap)
        assertEquals("1:20.123", sessionRow.bestLapTime)
        assertEquals(58, sessionRow.laps)
    }

    @Test
    fun pastRaceResult_positionsGained_handlesDNSAndPitLane() {
        val dns = sampleResults[0].copy(grid = 5, position = 20, status = "DNS")
        val pitStart = sampleResults[0].copy(grid = 0, position = 10, status = "Finished")

        assertEquals(0, dns.positionsGained)
        val withdrawn = sampleResults[0].copy(grid = 5, position = 22, positionText = "W", status = "Did not start")
        assertEquals(0, withdrawn.positionsGained)
        assertEquals(0, pitStart.positionsGained)
    }

    @Test
    fun pastRace_fastestLap_fallbacksToMinimumLapTimeIfRankMissing() {
        val raceWithoutRanks = sampleRace.copy(
            results = listOf(
                sampleResults[0].copy(fastestLapRank = null, fastestLapTime = "1:22.000"),
                sampleResults[1].copy(fastestLapRank = null, fastestLapTime = "1:21.000")
            )
        )
        val fl = raceWithoutRanks.fastestLap
        assertNotNull(fl)
        assertEquals("LEC", fl?.driverCode)
        assertEquals("1:21.000", fl?.fastestLapTime)
    }
}
