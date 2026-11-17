package com.stint.core.network.repository

import com.stint.core.network.dto.ConstructorDto
import com.stint.core.network.dto.DriverDto
import com.stint.core.network.dto.QualifyingResultItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualifyingMapperTest {

    private fun item(
        pos: Int, code: String, q1: String? = null, q2: String? = null, q3: String? = null
    ) = QualifyingResultItemDto(
        number = pos.toString(),
        position = pos.toString(),
        Driver = DriverDto(driverId = code.lowercase(), code = code, givenName = code, familyName = code),
        Constructor = ConstructorDto(constructorId = "team", name = "Team"),
        Q1 = q1, Q2 = q2, Q3 = q3
    )

    @Test
    fun parseLapSeconds_handlesAllFormats() {
        assertEquals(90.123, parseLapSeconds("1:30.123")!!, 1e-9)
        assertEquals(58.5, parseLapSeconds("58.5")!!, 1e-9)
        assertEquals(3723.456, parseLapSeconds("1:02:03.456")!!, 1e-9)
        assertNull(parseLapSeconds(""))
        assertNull(parseLapSeconds("abc"))
        assertNull(parseLapSeconds(null))
    }

    @Test
    fun poleShowsLapTime_restShowGapToSamePhaseBest() {
        val rows = mapJolpicaQualifying(
            listOf(
                item(1, "AAA", "1:31.000", "1:30.500", "1:30.000"),
                item(2, "BBB", "1:31.100", "1:30.600", "1:30.250")
            )
        )
        assertEquals("1:30.000", rows[0].timeOrGap)
        assertEquals("+0.250s", rows[1].timeOrGap)
    }

    @Test
    fun quickQ2Lap_neverProducesNegativeGapOrRawTime() {
        // P11's Q2 lap (1:29.800) is FASTER than pole's Q3 lap (1:30.000): that must not leak out
        // as a raw time or a negative gap. It is measured against the fastest Q2 time.
        val rows = mapJolpicaQualifying(
            listOf(
                item(1, "POL", "1:31.000", "1:30.200", "1:30.000"),
                item(11, "ELM", "1:30.900", "1:29.800"),
                item(12, "ELN", "1:30.950", "1:29.950")
            )
        )
        assertEquals("1:30.000", rows[0].timeOrGap)
        assertEquals("+0.000s", rows[1].timeOrGap)
        assertEquals("+0.150s", rows[2].timeOrGap)
        assertTrue(rows.drop(1).all { it.timeOrGap.startsWith("+") && !it.timeOrGap.startsWith("+-") })
    }

    @Test
    fun q1Eliminated_areComparedAgainstFastestQ1() {
        val rows = mapJolpicaQualifying(
            listOf(
                item(1, "POL", "1:31.000", "1:30.200", "1:30.000"),
                item(17, "Q1A", "1:31.500"),
                item(18, "Q1B", "1:31.800")
            )
        )
        assertEquals("+0.000s", rows[1].timeOrGap)
        assertEquals("+0.300s", rows[2].timeOrGap)
    }

    @Test
    fun rowsFollowOfficialPosition_notInputOrderOrLapTimes() {
        val rows = mapJolpicaQualifying(
            listOf(
                item(3, "CCC", "1:31.0", "1:30.0", "1:29.0"),
                item(1, "AAA", "1:31.0", "1:30.0", "1:30.0"),
                item(2, "BBB", "1:31.0", "1:30.0", "1:30.0")
            )
        )
        assertEquals(listOf(1, 2, 3), rows.map { it.position })
        assertEquals(listOf("AAA", "BBB", "CCC"), rows.map { it.code })
    }

    @Test
    fun driverWithoutTime_showsNoTime() {
        val rows = mapJolpicaQualifying(listOf(item(1, "AAA", "1:30.0", "1:29.5", "1:29.0"), item(22, "ZZZ")))
        assertEquals("SIN TIEMPO", rows[1].timeOrGap)
        assertNull(rows[1].bestLapTime)
    }
}
