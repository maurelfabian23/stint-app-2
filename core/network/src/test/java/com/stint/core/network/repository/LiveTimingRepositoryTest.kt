package com.stint.core.network.repository

import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.toDomain
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTimingRepositoryTest {

    private val repository = F1Repository.create()

    @Test
    fun getLatestOpenF1Session_returnsSession() = runBlocking {
        val session = repository.getLatestOpenF1Session()
        assertNotNull(session)
        assertTrue(session!!.session_key > 0)
    }

    @Test
    fun getLiveSessionData_contains22DriversAnd11Teams() = runBlocking {
        val liveData = repository.getLiveSessionData(0L)
        assertNotNull(liveData)
        assertEquals(22, liveData.drivers.size)

        val constructorIds = liveData.drivers.map { it.constructorId }.toSet()
        assertEquals(11, constructorIds.size)
        assertTrue(constructorIds.contains("audi"))
        assertTrue(constructorIds.contains("cadillac"))
        assertTrue(constructorIds.contains("ferrari"))
        assertTrue(constructorIds.contains("mercedes"))
        assertTrue(constructorIds.contains("red_bull"))
        assertTrue(constructorIds.contains("mclaren"))
        assertTrue(constructorIds.contains("aston_martin"))
        assertTrue(constructorIds.contains("alpine"))
        assertTrue(constructorIds.contains("williams"))
        assertTrue(constructorIds.contains("haas"))
        assertTrue(constructorIds.contains("rb"))

        // Verify specific Audi & Cadillac drivers
        val audiDrivers = liveData.drivers.filter { it.constructorId == "audi" }
        assertEquals(2, audiDrivers.size)
        assertTrue(audiDrivers.any { it.driverNumber == 27 })
        assertTrue(audiDrivers.any { it.driverNumber == 5 })

        val cadillacDrivers = liveData.drivers.filter { it.constructorId == "cadillac" }
        assertEquals(2, cadillacDrivers.size)
        assertTrue(cadillacDrivers.any { it.driverNumber == 77 })
        assertTrue(cadillacDrivers.any { it.driverNumber == 11 })

        // Verify carPositions covers 22 drivers or empty when relying on CircuitLayout polyline interpolation
        assertTrue(liveData.carPositions.isEmpty() || liveData.carPositions.size == 22)
    }

    @Test
    fun getSessionResults_contains22Rows() = runBlocking {
        val results = repository.getSessionResults(0L)
        assertEquals(22, results.size)
        assertEquals(1, results.first().position)
        assertEquals(22, results.last().position)
        assertEquals("VER", results.first().code)
        assertEquals("SAI", results.last().code)
    }

    @Test
    fun getOpenF1Positions_returnsPositionsList() = runBlocking {
        val positions = repository.getOpenF1Positions(11379L)
        assertNotNull(positions)
    }

    @Test
    fun getDriverTelemetry_returnsValidTelemetry() = runBlocking {
        val telemetry = repository.getDriverTelemetry(0L, 4)
        assertNotNull(telemetry)
        assertTrue(telemetry!!.speed > 0)
        assertTrue(telemetry.rpm > 0)
    }

    @Test
    fun getDriverRadios_returnsClips() = runBlocking {
        val radios = repository.getDriverRadios(0L, 16)
        assertTrue(radios.isNotEmpty())
        assertEquals(16, radios.first().driverNumber)
    }

    @Test
    fun liveTimingRepository_factoryAndSnapshot() = runBlocking {
        val realtimeRepo = LiveTimingRepository.create()
        val snapshot = realtimeRepo.getLiveSessionSnapshot(0L)
        assertNotNull(snapshot)
        assertTrue(snapshot.drivers.isNotEmpty())
    }

    @Test
    fun relayDto_toDomain_mappingIntegrity() {
        val relayDto = com.stint.core.network.dto.RelayLiveSessionDto(
            sessionKey = 9999L,
            sessionName = "Gran Premio 2026",
            sessionType = "RACE",
            raceStatus = "SAFETY_CAR",
            lapOrTimeString = "VUELTA 22 / 58",
            currentLap = 22,
            totalLaps = 58,
            weather = com.stint.core.network.dto.RelayWeatherDto(
                airTemp = 26f,
                trackTemp = 42f,
                humidity = 35f,
                rainfall = false,
                windSpeed = 3.1f
            ),
            drivers = listOf(
                com.stint.core.network.dto.RelayDriverTimingDto(
                    position = 1,
                    driverNumber = 4,
                    code = "NOR",
                    firstName = "Lando",
                    lastName = "Norris",
                    constructorId = "mclaren",
                    constructorName = "McLaren",
                    gapToLeader = "LEADER",
                    intervalToAhead = "-",
                    s1Color = "PURPLE",
                    s2Color = "GREEN",
                    s3Color = "YELLOW",
                    tyreCompound = "MEDIUM",
                    tyreLaps = 15,
                    currentLap = 22,
                    speed = 312,
                    rpm = 11800,
                    gear = 7,
                    throttle = 1.0f,
                    brake = 0.0f,
                    drs = true
                )
            ),
            carPositions = mapOf(
                "4" to com.stint.core.network.dto.RelayCarPositionDto(
                    driverNumber = 4,
                    x = 120f,
                    y = 250f,
                    z = 0f,
                    normalizedX = 0.5f,
                    normalizedY = 0.7f
                )
            ),
            raceControl = listOf(
                com.stint.core.network.dto.RelayRaceControlDto(
                    category = "SafetyCar",
                    flag = "SAFETY_CAR",
                    message = "SAFETY CAR DEPLOYED",
                    scope = "Track",
                    sector = null,
                    time = "14:35:00"
                )
            )
        )

        val domain = relayDto.toDomain()
        assertEquals(9999L, domain.sessionKey)
        assertEquals("Gran Premio 2026", domain.sessionName)
        assertEquals(com.stint.core.model.LiveTimingStatus.SAFETY_CAR, domain.raceStatus)
        assertEquals(com.stint.core.model.SessionType.RACE, domain.sessionType)
        assertEquals("VUELTA 22 / 58", domain.lapOrTimeString)
        assertEquals(1, domain.drivers.size)

        val driver = domain.drivers.first()
        assertEquals("NOR", driver.code)
        assertEquals(com.stint.core.model.SectorColor.PURPLE, driver.s1Color)
        assertEquals(com.stint.core.model.SectorColor.GREEN, driver.s2Color)
        assertEquals(com.stint.core.model.SectorColor.YELLOW, driver.s3Color)
        assertEquals(com.stint.core.model.TyreCompound.MEDIUM, driver.tyreCompound)
        assertEquals(15, driver.tyreLaps)
        assertNotNull(driver.telemetry)
        assertEquals(312, driver.telemetry?.speed)
        assertTrue(driver.telemetry?.drs == true)

        assertEquals(1, domain.carPositions.size)
        assertEquals(120f, domain.carPositions[4]?.x ?: 0f, 0.001f)

        assertEquals(1, domain.raceControl.size)
        assertEquals("SAFETY CAR DEPLOYED", domain.raceControl.first().message)
    }

    @Test
    fun relayDto_nativeStandingsPayload_deserializesAndMapsToDomain() {
        val rawJson = """
        {
            "SessionName": "Practice 1",
            "RaceStatus": "GREEN",
            "Leaderboard": ["4", "27", "77"],
            "Lines": {
                "4": {
                    "RacingNumber": "4",
                    "Position": 1,
                    "GapToLeader": {"Value": "LEADER"},
                    "IntervalToPositionAhead": {"Value": "-"},
                    "BestLapTime": {"Value": "1:20.145"},
                    "LastLapTime": {"Value": "1:20.500"},
                    "InPit": false,
                    "NumberOfLaps": 18,
                    "TyreCompound": "MEDIUM",
                    "TyreLaps": 8
                },
                "27": {
                    "RacingNumber": "27",
                    "Position": "2",
                    "GapToLeader": {"Value": "+0.342"},
                    "IntervalToPositionAhead": {"Value": "+0.342"},
                    "BestLapTime": "1:20.487",
                    "InPit": true,
                    "NumberOfLaps": 15,
                    "TyreCompound": "HARD",
                    "TyreLaps": 12
                },
                "77": {
                    "RacingNumber": "77",
                    "Position": 3,
                    "GapToLeader": "+0.512",
                    "IntervalToPositionAhead": "+0.170",
                    "BestLapTime": "1:20.657",
                    "InPit": false,
                    "NumberOfLaps": 14,
                    "TyreCompound": "SOFT",
                    "TyreLaps": 4
                }
            }
        }
        """.trimIndent()

        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val dto = json.decodeFromString<com.stint.core.network.dto.RelayLiveSessionDto>(rawJson)
        val domain = dto.toDomain()

        assertEquals("Practice 1", domain.sessionName)
        assertEquals(com.stint.core.model.LiveTimingStatus.GREEN, domain.raceStatus)
        assertEquals(3, domain.drivers.size)

        // Driver 4 -> Norris (McLaren)
        val p1 = domain.drivers[0]
        assertEquals(4, p1.driverNumber)
        assertEquals("NOR", p1.code)
        assertEquals("mclaren", p1.constructorId)
        assertEquals("LEADER", p1.gapToLeader)
        assertEquals("1:20.145", p1.bestLapTime)
        assertEquals(false, p1.inPit)

        // Driver 27 -> Hulkenberg (Audi)
        val p2 = domain.drivers[1]
        assertEquals(27, p2.driverNumber)
        assertEquals("HUL", p2.code)
        assertEquals("audi", p2.constructorId)
        assertEquals("+0.342", p2.gapToLeader)
        assertEquals(true, p2.inPit)

        // Driver 77 -> Bottas (Cadillac)
        val p3 = domain.drivers[2]
        assertEquals(77, p3.driverNumber)
        assertEquals("BOT", p3.code)
        assertEquals("cadillac", p3.constructorId)
        assertEquals("+0.512", p3.gapToLeader)
    }
}
