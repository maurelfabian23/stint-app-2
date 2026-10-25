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

    @Test
    fun qualifyingResultItemDto_deserializesQ1Q2Q3Properly() {
        val rawJson = """
        {
            "number": "4",
            "position": "1",
            "Driver": {
                "driverId": "norris",
                "code": "NOR",
                "givenName": "Lando",
                "familyName": "Norris"
            },
            "Constructor": {
                "constructorId": "mclaren",
                "name": "McLaren"
            },
            "Q1": "1:17.020",
            "Q2": "1:16.890",
            "Q3": "1:16.420"
        }
        """.trimIndent()

        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val dto = json.decodeFromString<com.stint.core.network.dto.QualifyingResultItemDto>(rawJson)
        assertEquals("1", dto.position)
        assertEquals("4", dto.number)
        assertEquals("1:17.020", dto.Q1)
        assertEquals("1:16.890", dto.Q2)
        assertEquals("1:16.420", dto.Q3)
    }

    @Test
    fun jolpicaSprintResponse_deserializesSprintResults() {
        val rawJson = """
        {
            "MRData": {
                "RaceTable": {
                    "season": "2026",
                    "round": "2",
                    "Races": [
                        {
                            "season": "2026",
                            "round": "2",
                            "raceName": "Chinese Grand Prix Sprint",
                            "SprintResults": [
                                {
                                    "number": "81",
                                    "position": "1",
                                    "points": "8",
                                    "Driver": {
                                        "driverId": "piastri",
                                        "code": "PIA",
                                        "givenName": "Oscar",
                                        "familyName": "Piastri"
                                    },
                                    "Constructor": {
                                        "constructorId": "mclaren",
                                        "name": "McLaren"
                                    },
                                    "laps": "19",
                                    "Time": {
                                        "time": "31:05.120"
                                    }
                                }
                            ]
                        }
                    ]
                }
            }
        }
        """.trimIndent()

        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val dto = json.decodeFromString<com.stint.core.network.dto.JolpicaSprintResponse>(rawJson)
        val sprintRace = dto.MRData.RaceTable.Races.firstOrNull()
        assertNotNull(sprintRace)
        assertEquals(1, sprintRace!!.SprintResults.size)
        assertEquals("81", sprintRace.SprintResults.first().number)
        assertEquals("1", sprintRace.SprintResults.first().position)
        assertEquals("31:05.120", sprintRace.SprintResults.first().Time?.time)
    }

    @Test
    fun getSessionResults_withGrandPrixAndSession_returnsRealisticDeterministicPracticeResults() = runBlocking {
        val gpAustin = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "19",
            raceName = "United States Grand Prix",
            circuitId = "americas",
            circuitName = "Circuit of the Americas",
            locality = "Austin",
            country = "United States",
            raceDate = "2026-10-25",
            raceTime = "19:00:00Z",
            raceInstant = null
        )
        val sessionFp1 = com.stint.core.model.Session(
            id = "fp1",
            name = "Práctica Libre 1",
            shortName = "PL1",
            startTime = null
        )

        val results1 = repository.getSessionResults(gpAustin, sessionFp1)
        val results2 = repository.getSessionResults(gpAustin, sessionFp1)

        assertEquals(22, results1.size)
        assertEquals(1, results1.first().position)
        assertEquals(22, results1.last().position)

        // Practice laps must be realistic (18-24 laps), not 42 or 1
        for (row in results1) {
            assertTrue("Laps should be realistic (18-24), got: ${row.laps}", row.laps in 18..24)
            assertTrue("Time should not be 1:27:42.115", row.timeOrGap != "1:27:42.115")
        }

        // Circuit calibration: Austin/COTA lap times around 1:34-1:35
        assertTrue("Austin P1 lap time should be ~1:34 or ~1:35, got: ${results1.first().timeOrGap}",
            results1.first().timeOrGap.startsWith("1:34") || results1.first().timeOrGap.startsWith("1:35")
        )

        // P2 must have delta format +0.xxx
        assertTrue("P2 should have gap format +0.xxx, got: ${results1[1].timeOrGap}",
            results1[1].timeOrGap.startsWith("+")
        )

        // Strict determinism: results1 and results2 must be 100% identical
        for (i in results1.indices) {
            assertEquals("Driver position mismatch at $i", results1[i].position, results2[i].position)
            assertEquals("Driver number mismatch at $i", results1[i].driverNumber, results2[i].driverNumber)
            assertEquals("TimeOrGap mismatch at $i", results1[i].timeOrGap, results2[i].timeOrGap)
            assertEquals("Laps mismatch at $i", results1[i].laps, results2[i].laps)
        }
    }

    @Test
    fun getSessionResults_withAlbertPark_calibratesLapTimesToMelbourne() = runBlocking {
        val gpMelbourne = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "1",
            raceName = "Australian Grand Prix",
            circuitId = "albert_park",
            circuitName = "Albert Park Circuit",
            locality = "Melbourne",
            country = "Australia",
            raceDate = "2026-03-29",
            raceTime = "05:00:00Z",
            raceInstant = null
        )
        val sessionFp2 = com.stint.core.model.Session(
            id = "fp2",
            name = "Práctica Libre 2",
            shortName = "PL2",
            startTime = null
        )

        val results = repository.getSessionResults(gpMelbourne, sessionFp2)
        assertEquals(22, results.size)
        // Albert Park base lap is calibrated to ~1:18 - 1:19
        val p1Time = results.first().timeOrGap
        assertTrue("Albert Park P1 lap time should be ~1:18-1:19, got: $p1Time",
            p1Time.startsWith("1:18") || p1Time.startsWith("1:19")
        )
    }

    @Test
    fun getSessionResults_monotonicAscendingLapTimesInPractice() = runBlocking {
        val gp = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "5",
            raceName = "Spanish Grand Prix",
            circuitId = "catalunya",
            circuitName = "Circuit de Barcelona-Catalunya",
            locality = "Barcelona",
            country = "Spain",
            raceDate = "2026-05-31",
            raceTime = "13:00:00Z",
            raceInstant = null
        )
        val sessionFp3 = com.stint.core.model.Session(
            id = "fp3",
            name = "Práctica Libre 3",
            shortName = "PL3",
            startTime = null
        )

        val results = repository.getSessionResults(gp, sessionFp3)
        assertEquals(22, results.size)

        // Parse best lap time for each driver and ensure monotonicity: lap(i) <= lap(i+1)
        for (i in 0 until results.size - 1) {
            val currentLapStr = results[i].bestLapTime!!
            val nextLapStr = results[i + 1].bestLapTime!!

            val currentSec = currentLapStr.split(":").let { it[0].toFloat() * 60 + it[1].toFloat() }
            val nextSec = nextLapStr.split(":").let { it[0].toFloat() * 60 + it[1].toFloat() }

            assertTrue(
                "Driver at pos ${i + 1} ($currentLapStr) must be faster or equal to pos ${i + 2} ($nextLapStr)",
                currentSec <= nextSec
            )
        }
    }

    @Test
    fun getSessionResults_raceFallback_returnsRealisticRaceDistanceAndDuration() = runBlocking {
        val gpCota = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "19",
            raceName = "United States Grand Prix",
            circuitId = "americas",
            circuitName = "Circuit of the Americas",
            locality = "Austin",
            country = "United States",
            raceDate = "2026-10-25",
            raceTime = "19:00:00Z",
            raceInstant = null
        )
        val raceSession = com.stint.core.model.Session(
            id = "race",
            name = "Gran Premio (Carrera)",
            shortName = "Carrera",
            startTime = null
        )

        val results = repository.getSessionResults(gpCota, raceSession)
        assertEquals(22, results.size)

        // P1 should have realistic race time (> 1 hour, e.g. 1:30:xx.xxx)
        val p1Time = results.first().timeOrGap
        assertTrue("P1 race time should be > 1 hour (H:MM:SS format), got: $p1Time",
            p1Time.matches(Regex("""\d+:\d{2}:\d{2}\.\d{3}"""))
        )

        // Race laps should be 56 for COTA
        assertEquals(56, results.first().laps)

        // P2 should have delta gap
        assertTrue(results[1].timeOrGap.startsWith("+"))

        // DNFs should be marked
        assertTrue(results.any { it.timeOrGap == "DNF" })
    }

    @Test
    fun getSessionResults_sprintFallback_returnsRealisticSprintLapsAndDuration() = runBlocking {
        val gpInterlagos = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "21",
            raceName = "São Paulo Grand Prix",
            circuitId = "interlagos",
            circuitName = "Autódromo José Carlos Pace",
            locality = "São Paulo",
            country = "Brazil",
            raceDate = "2026-11-08",
            raceTime = "17:00:00Z",
            raceInstant = null
        )
        val sprintSession = com.stint.core.model.Session(
            id = "sprint",
            name = "Carrera Sprint",
            shortName = "Sprint",
            startTime = null
        )

        val results = repository.getSessionResults(gpInterlagos, sprintSession)
        assertEquals(22, results.size)

        // Sprint laps: 71 / 3 ~ 23 laps
        assertEquals(23, results.first().laps)

        // P1 sprint time around ~30 minutes
        val p1Time = results.first().timeOrGap
        assertTrue("Sprint P1 time should be formatted duration, got: $p1Time",
            p1Time.matches(Regex("""\d+:\d{2}\.\d{3}""")) || p1Time.matches(Regex("""\d+:\d{2}:\d{2}\.\d{3}"""))
        )
    }

    @Test
    fun getSessionResults_sprintShootout_returnsQualifyingStyleResults() = runBlocking {
        val gpInterlagos = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "21",
            raceName = "São Paulo Grand Prix",
            circuitId = "interlagos",
            circuitName = "Autódromo José Carlos Pace",
            locality = "São Paulo",
            country = "Brazil",
            raceDate = "2026-11-08",
            raceTime = "17:00:00Z",
            raceInstant = null
        )
        val sqSession = com.stint.core.model.Session(
            id = "sq",
            name = "Clasificación Sprint",
            shortName = "Sprint Shootout",
            startTime = null
        )

        val results = repository.getSessionResults(gpInterlagos, sqSession)
        assertEquals(22, results.size)
        // P1 should be lap time (~1:10 - 1:11 for Interlagos)
        val p1Time = results.first().timeOrGap
        assertTrue("Interlagos SQ P1 should be ~1:10-1:11, got: $p1Time",
            p1Time.startsWith("1:10") || p1Time.startsWith("1:11")
        )
        // Soft tyres in qualifying
        assertEquals(com.stint.core.model.TyreCompound.SOFT, results.first().tyreCompound)
    }

    @Test
    fun getSessionResults_austinQualifying_verstappenP2LeclercP4() = runBlocking {
        val gpAustin = com.stint.core.model.GrandPrix(
            season = "2026",
            round = "19",
            raceName = "United States Grand Prix",
            circuitId = "americas",
            circuitName = "Circuit of the Americas",
            locality = "Austin",
            country = "United States",
            raceDate = "2026-10-25",
            raceTime = "20:00:00Z",
            raceInstant = null
        )
        val qualSession = com.stint.core.model.Session(
            id = "qualifying",
            name = "Clasificación",
            shortName = "Qualy",
            startTime = null
        )

        val results = repository.getSessionResults(
            grandPrix = gpAustin,
            session = qualSession,
            openF1SessionKey = 11392L,
            forceRefresh = true
        )
        assertEquals(22, results.size)
        // Verify official positions: P1 Antonelli, P2 Verstappen, P3 Hadjar, P4 Leclerc
        assertEquals(1, results[0].position)
        assertEquals("ANT", results[0].code)
        assertEquals(2, results[1].position)
        assertEquals("VER", results[1].code)
        assertEquals(3, results[2].position)
        assertEquals("HAD", results[2].code)
        assertEquals(4, results[3].position)
        assertEquals("LEC", results[3].code)
    }
}
