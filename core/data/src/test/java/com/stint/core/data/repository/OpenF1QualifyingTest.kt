package com.stint.core.data.repository

import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1LapDto
import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.OpenF1RaceControlDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q1/Q2/Q3 reconstruction from OpenF1 using the windows announced by race control. */
class OpenF1QualifyingTest {

    // Shape of a real session: Q1 16:00-16:18, Q2 16:25-16:48 (red flag in the middle), Q3 16:57-17:09.
    private fun at(hm: String) = "2026-05-02T$hm:00+00:00"

    private fun rc(time: String, phase: Int?, category: String, message: String, flag: String? = null) =
        OpenF1RaceControlDto(category = category, date = at(time), flag = flag, message = message, qualifying_phase = phase)

    private val raceControl = listOf(
        rc("16:00", 1, "SessionStatus", "SESSION STARTED"),
        rc("16:18", 1, "Flag", "CHEQUERED FLAG", flag = "CHEQUERED"),
        rc("16:18", 1, "SessionStatus", "SESSION FINISHED"),
        rc("16:25", 2, "SessionStatus", "SESSION STARTED"),
        rc("16:29", 2, "SessionStatus", "SESSION ABORTED"),
        rc("16:37", 2, "SessionStatus", "SESSION STARTED"),
        rc("16:48", 2, "SessionStatus", "SESSION FINISHED"),
        rc("16:57", 3, "SessionStatus", "SESSION STARTED"),
        rc("17:09", 3, "SessionStatus", "SESSION FINISHED")
    )

    private fun driver(n: Int, name: String) =
        OpenF1DriverDto(driver_number = n, name_acronym = name, first_name = name, last_name = "X$n", team_name = "McLaren")

    private val drivers = listOf(driver(1, "AAA"), driver(2, "BBB"), driver(3, "CCC"), driver(4, "DDD"))

    private fun lap(n: Int, time: String, seconds: Float, number: Int, pitOut: Boolean = false) =
        OpenF1LapDto(date_start = at(time), driver_number = n, lap_duration = seconds, lap_number = number, is_pit_out_lap = pitOut)

    private val positions = listOf(
        OpenF1PositionDto(driver_number = 1, position = 2), OpenF1PositionDto(driver_number = 1, position = 1),
        OpenF1PositionDto(driver_number = 2, position = 2), OpenF1PositionDto(driver_number = 3, position = 3),
        OpenF1PositionDto(driver_number = 4, position = 4)
    )

    private val laps = listOf(
        // AAA: best Q3 lap (89.5) was deleted by the stewards, a faster pit-out lap must be ignored too.
        lap(1, "16:05", 90.5f, 3), lap(1, "16:40", 90.2f, 9), lap(1, "17:00", 89.9f, 15),
        lap(1, "17:03", 89.5f, 16), lap(1, "17:05", 80.0f, 17, pitOut = true),
        lap(2, "16:06", 90.9f, 3), lap(2, "16:41", 90.4f, 9), lap(2, "17:01", 90.1f, 15),
        // between Q1 and Q2: belongs to no part
        lap(2, "16:20", 85.0f, 6),
        lap(3, "16:07", 91.0f, 3), lap(3, "16:42", 90.6f, 7), lap(3, "16:43", 90.9f, 8),
        // DDD: this lap STARTED before the chequered flag and finishes after it: it counts for Q1
        lap(4, "16:08", 91.5f, 3), lap(4, "16:17", 91.2f, 6)
    )

    private val deletions = listOf(
        rc("17:04", null, "Other", "CAR 1 (AAA) TIME 1:29.500 DELETED - TRACK LIMITS AT TURN 13 LAP 16 17:03:55"),
        rc("16:44", null, "Other", "CAR 3 (CCC) LAP DELETED - TRACK LIMITS AT TURN 10 LAP 7 16:42:50")
    )

    private fun entries(rc: List<OpenF1RaceControlDto> = raceControl + deletions, pos: List<OpenF1PositionDto> = positions) =
        openF1QualifyingEntries(drivers, pos, laps, rc) { "mclaren" }

    @Test
    fun phaseWindows_includeAFirstPartLeftUntagged() {
        val untagged = raceControl.map { if (it.qualifying_phase == 1) it.copy(qualifying_phase = null) else it }

        assertEquals(qualifyingPhaseWindows(raceControl), qualifyingPhaseWindows(untagged))
    }

    @Test
    fun phaseWindows_withoutAnyTag_areUnknown() {
        assertTrue(qualifyingPhaseWindows(raceControl.map { it.copy(qualifying_phase = null) }).isEmpty())
    }

    @Test
    fun raceControl_isReadableWithNumericPhases_asOpenF1SendsThem() {
        val body = """[{"category":"SessionStatus","message":"SESSION STARTED","qualifying_phase":2},
                       {"category":"Flag","message":"GREEN","qualifying_phase":null}]"""

        val events = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(kotlinx.serialization.builtins.ListSerializer(OpenF1RaceControlDto.serializer()), body)

        assertEquals(listOf(2, null), events.map { it.qualifying_phase })
    }

    @Test
    fun phaseWindows_spanRedFlagInterruptions() {
        val windows = qualifyingPhaseWindows(raceControl)
        assertEquals(setOf(1, 2, 3), windows.keys)
        val q2 = windows.getValue(2)
        assertEquals("start = the FIRST 'SESSION STARTED' of the part", java.time.Instant.parse("2026-05-02T16:25:00Z"), q2.start)
        assertEquals("end = 'SESSION FINISHED', after the abort and restart", java.time.Instant.parse("2026-05-02T16:48:00Z"), q2.end)
    }

    @Test
    fun phaseWindows_areEmptyWithoutRaceControl() {
        assertTrue(qualifyingPhaseWindows(emptyList()).isEmpty())
    }

    @Test
    fun deletedLaps_areParsedFromBothMessageShapes() {
        val deleted = parseDeletedLaps(deletions)
        assertTrue(deleted.contains(1, lap(1, "17:03", 89.5f, 16)))   // by time (1:29.500)
        assertTrue(deleted.contains(3, lap(3, "16:42", 90.6f, 7)))    // by lap number
        assertTrue(!deleted.contains(1, lap(1, "17:00", 89.9f, 15)))
        assertTrue(!deleted.contains(2, lap(2, "17:03", 89.5f, 16)))  // same time, another car
    }

    @Test
    fun eachDriver_getsTheirBestValidLapOfEachPart() {
        val byNumber = entries().associateBy { it.driverNumber }

        val a = byNumber.getValue(1)
        assertEquals("1:30.500", a.q1)
        assertEquals("1:30.200", a.q2)
        assertEquals("deleted lap and pit-out lap are ignored", "1:29.900", a.q3)

        val c = byNumber.getValue(3)
        assertEquals("1:31.000", c.q1)
        assertEquals("the best Q2 lap was deleted: the next one counts", "1:30.900", c.q2)
        assertNull(c.q3)

        val d = byNumber.getValue(4)
        assertEquals("a lap started before the chequered flag counts", "1:31.200", d.q1)
        assertNull(d.q2)
    }

    @Test
    fun aLapBetweenParts_belongsToNone() {
        val b = entries().first { it.driverNumber == 2 }
        assertEquals("1:30.900", b.q1)   // not the 85.0 s lap run between Q1 and Q2
    }

    @Test
    fun finalClassification_hasGapsMeasuredWithinTheSamePart() {
        val rows = buildQualifyingRows(entries())

        assertEquals(listOf(1, 2, 3, 4), rows.map { it.position })
        assertEquals("pole shows its lap time", "1:29.900", rows[0].timeOrGap)
        assertEquals("+0.200s", rows[1].timeOrGap)   // 1:30.100 vs 1:29.900, both Q3
        assertEquals("only driver out in Q2", "+0.000s", rows[2].timeOrGap)
        assertEquals("only driver out in Q1", "+0.000s", rows[3].timeOrGap)
        assertTrue(rows.none { it.timeOrGap.startsWith("+-") })
    }

    @Test
    fun withoutRaceControl_everyLapCountsAsOnePart_andPositionsStillComeFromTheFeed() {
        val rows = buildQualifyingRows(entries(rc = emptyList()))
        assertEquals(listOf(1, 2, 3, 4), rows.map { it.position })
        assertNotNull(rows[0].bestLapTime)
    }

    @Test
    fun withoutPositions_driversAreRankedByTheirBestLap() {
        val ranked = entries(pos = emptyList())
        assertEquals(listOf(1, 2, 3, 4), ranked.map { it.position })
        assertEquals("fastest (AAA, 1:29.900) is P1", 1, ranked.first { it.driverNumber == 1 }.position)
        assertEquals("slowest (DDD) is last", 4, ranked.first { it.driverNumber == 4 }.position)
    }

    @Test
    fun driversMissingFromTheFeed_goAfterTheClassifiedOnes() {
        val partial = positions.filter { it.driver_number != 4 }
        val e = entries(pos = partial)
        assertEquals(4, e.first { it.driverNumber == 4 }.position)
        assertEquals(e.map { it.position }.toSet(), setOf(1, 2, 3, 4))
    }

    @Test
    fun formatLapTime_roundsToMilliseconds() {
        assertEquals("1:29.900", formatLapTime(89.9f))
        assertEquals("0:58.000", formatLapTime(58f))
        assertEquals("2:00.001", formatLapTime(120.001f))
    }
}
