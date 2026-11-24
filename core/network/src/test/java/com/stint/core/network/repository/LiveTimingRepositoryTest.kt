package com.stint.core.network.repository

import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure DTO-parsing tests (hermetic: no network, no database).
 * Repository behaviour tests live in MockEngine-based test classes.
 */
class LiveTimingRepositoryTest {

    @Test
    fun relayDto_withoutTotalLaps_neverInventsATotal() {
        val domain = com.stint.core.network.dto.RelayLiveSessionDto(
            sessionType = "RACE",
            currentLap = 12
        ).toDomain()

        // Honest data: no "/ 58" when the relay did not send the total.
        assertEquals("VUELTA 12", domain.lapOrTimeString)
        assertEquals(12, domain.currentLap)
        assertEquals(null, domain.totalLaps)
    }

    @Test
    fun relayDto_exposesStructuredLapProgress() {
        val domain = com.stint.core.network.dto.RelayLiveSessionDto(
            sessionType = "RACE",
            currentLap = 22,
            totalLaps = 58
        ).toDomain()

        assertEquals(22, domain.currentLap)
        assertEquals(58, domain.totalLaps)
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
}
