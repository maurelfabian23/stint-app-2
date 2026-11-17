package com.stint.core.network.datasource

import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestorePastRacesDataSourceTest {

    private val dataSource = FirestorePastRacesDataSource(
        firestoreProvider = { null } // Test offline/no-firebase fallback
    )

    @Test
    fun parseResultMap_parsesValidMapWithNumberTypes() {
        val rawMap = mapOf<String, Any?>(
            "position" to 1L,
            "positionText" to "1",
            "points" to 25.0,
            "driverId" to "russell",
            "permanentNumber" to "63",
            "driverCode" to "RUS",
            "givenName" to "George",
            "familyName" to "Russell",
            "fullName" to "George Russell",
            "constructorId" to "mercedes",
            "constructorName" to "Mercedes",
            "grid" to 1L,
            "laps" to 58L,
            "status" to "Finished",
            "time" to "1:24:12.345",
            "fastestLapRank" to 1L,
            "fastestLapTime" to "1:19.456"
        )

        val result = dataSource.parseResultMap(rawMap)
        assertNotNull(result)
        assertEquals(1, result?.position)
        assertEquals("1", result?.positionText)
        assertEquals(25f, result?.points ?: 0f, 0.001f)
        assertEquals("russell", result?.driverId)
        assertEquals("63", result?.permanentNumber)
        assertEquals("RUS", result?.driverCode)
        assertEquals("George Russell", result?.fullName)
        assertEquals("mercedes", result?.constructorId)
        assertEquals(1, result?.grid)
        assertEquals(58, result?.laps)
        assertEquals("Finished", result?.status)
        assertEquals("1:24:12.345", result?.time)
        assertEquals(1, result?.fastestLapRank)
        assertEquals("1:19.456", result?.fastestLapTime)
    }

    @Test
    fun parseResultMap_handlesStringNumbersAndDefaults() {
        val rawMap = mapOf<String, Any?>(
            "position" to "3",
            "positionText" to "3",
            "points" to "15",
            "driverId" to "norris",
            "permanentNumber" to 4L, // number instead of string
            "driverCode" to "NOR",
            "givenName" to "Lando",
            "familyName" to "Norris",
            // fullName missing, should default to "Lando Norris"
            "constructorId" to "mclaren",
            "constructorName" to "McLaren",
            "grid" to 2L,
            "laps" to 58L
        )

        val result = dataSource.parseResultMap(rawMap)
        assertNotNull(result)
        assertEquals(3, result?.position)
        assertEquals(15f, result?.points ?: 0f, 0.001f)
        assertEquals("4", result?.permanentNumber)
        assertEquals("Lando Norris", result?.fullName)
        assertEquals("Finished", result?.status)
        assertNull(result?.time)
        assertNull(result?.fastestLapRank)
    }

    @Test
    fun parseResultMap_filtersOutBlankAndNullStringTimes() {
        val rawMap = mapOf<String, Any?>(
            "position" to 1L,
            "driverId" to "leclerc",
            "time" to "",
            "fastestLapTime" to "null"
        )

        val result = dataSource.parseResultMap(rawMap)
        assertNotNull(result)
        assertNull(result?.time)
        assertNull(result?.fastestLapTime)
    }

    @Test
    fun getPastRaces_returnsEmptyWhenFirestoreNull() = kotlinx.coroutines.runBlocking {
        val races = dataSource.getPastRaces("2026")
        assertTrue(races.isEmpty())
    }

    @Test
    fun fakePastRacesDataSource_returnsDataCorrectly() = kotlinx.coroutines.runBlocking {
        val fakeRace = PastRace(
            season = "2026",
            round = 1,
            raceName = "Australian Grand Prix",
            circuitId = "albert_park",
            circuitName = "Albert Park Circuit",
            country = "Australia",
            locality = "Melbourne",
            date = "2026-03-15",
            resultsCount = 1,
            results = listOf(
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
                    grid = 1,
                    laps = 58,
                    status = "Finished",
                    time = "1:23:45.678"
                )
            )
        )

        var forceRefreshCalled = false
        val fakeSource = object : PastRacesDataSource {
            override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> {
                if (forceRefresh) forceRefreshCalled = true
                return listOf(fakeRace)
            }
            override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? =
                if (round == 1) fakeRace else null
        }

        val all = fakeSource.getPastRaces("2026", forceRefresh = true)
        assertEquals(1, all.size)
        assertTrue(forceRefreshCalled)
        assertEquals("Australian Grand Prix", all.first().raceName)
        assertEquals(fakeRace, fakeSource.getPastRaceByRound(1, "2026"))
        assertNull(fakeSource.getPastRaceByRound(2, "2026"))
    }
}
