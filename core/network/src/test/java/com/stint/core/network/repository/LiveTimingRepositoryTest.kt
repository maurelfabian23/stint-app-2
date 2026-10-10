package com.stint.core.network.repository

import com.stint.core.network.dto.OpenF1PositionDto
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
}
