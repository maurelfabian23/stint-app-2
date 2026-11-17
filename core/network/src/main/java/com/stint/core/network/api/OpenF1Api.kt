package com.stint.core.network.api

import com.stint.core.network.dto.OpenF1CarDataDto
import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1IntervalDto
import com.stint.core.network.dto.OpenF1LapDto
import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.OpenF1RaceControlDto
import com.stint.core.network.dto.OpenF1SessionDto
import com.stint.core.network.dto.OpenF1StintDto
import com.stint.core.network.dto.OpenF1TeamRadioDto
import com.stint.core.network.dto.OpenF1WeatherDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * OpenF1 API. Pure transport: raw DTOs, errors propagate. Query values go through Ktor's
 * `parameter()` so they are always correctly encoded (no manual string concatenation).
 */
class OpenF1Api(private val client: HttpClient) {

    /** The most recent session known to OpenF1 (`session_key=latest`). */
    suspend fun latestSessions(): List<OpenF1SessionDto> =
        client.get("$BASE/sessions") { parameter("session_key", "latest") }.body()

    suspend fun session(sessionKey: Long): List<OpenF1SessionDto> =
        client.get("$BASE/sessions") { parameter("session_key", sessionKey) }.body()

    /** Sessions filtered by country and/or year (both optional). */
    suspend fun sessions(countryName: String?, year: Int?): List<OpenF1SessionDto> =
        client.get("$BASE/sessions") {
            if (!countryName.isNullOrBlank()) parameter("country_name", countryName)
            if (year != null) parameter("year", year)
        }.body()

    /** Drivers of the most recent session (used for headshots). */
    suspend fun latestDrivers(): List<OpenF1DriverDto> =
        client.get("$BASE/drivers") { parameter("session_key", "latest") }.body()

    suspend fun drivers(sessionKey: Long): List<OpenF1DriverDto> = forSession("drivers", sessionKey)
    suspend fun intervals(sessionKey: Long): List<OpenF1IntervalDto> = forSession("intervals", sessionKey)
    suspend fun laps(sessionKey: Long): List<OpenF1LapDto> = forSession("laps", sessionKey)
    suspend fun stints(sessionKey: Long): List<OpenF1StintDto> = forSession("stints", sessionKey)
    suspend fun weather(sessionKey: Long): List<OpenF1WeatherDto> = forSession("weather", sessionKey)
    suspend fun raceControl(sessionKey: Long): List<OpenF1RaceControlDto> = forSession("race_control", sessionKey)
    suspend fun positions(sessionKey: Long): List<OpenF1PositionDto> = forSession("position", sessionKey)

    suspend fun carData(sessionKey: Long, driverNumber: Int): List<OpenF1CarDataDto> =
        client.get("$BASE/car_data") {
            parameter("session_key", sessionKey)
            parameter("driver_number", driverNumber)
        }.body()

    suspend fun teamRadio(sessionKey: Long, driverNumber: Int): List<OpenF1TeamRadioDto> =
        client.get("$BASE/team_radio") {
            parameter("session_key", sessionKey)
            parameter("driver_number", driverNumber)
        }.body()

    private suspend inline fun <reified T> forSession(endpoint: String, sessionKey: Long): List<T> =
        client.get("$BASE/$endpoint") { parameter("session_key", sessionKey) }.body()

    private companion object {
        const val BASE = "https://api.openf1.org/v1"
    }
}
