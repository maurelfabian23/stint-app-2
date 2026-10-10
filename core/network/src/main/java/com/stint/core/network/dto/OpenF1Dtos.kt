package com.stint.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class OpenF1SessionDto(
    val session_key: Long,
    val session_name: String,
    val session_type: String? = null,
    val date_start: String? = null,
    val date_end: String? = null,
    val meeting_key: Long? = null,
    val circuit_key: Long? = null,
    val circuit_short_name: String? = null,
    val country_code: String? = null,
    val country_name: String? = null,
    val location: String? = null,
    val year: Int? = null,
    val is_cancelled: Boolean = false
)

@Serializable
data class OpenF1MeetingDto(
    val meeting_key: Long,
    val meeting_name: String,
    val meeting_official_name: String? = null,
    val location: String? = null,
    val country_name: String? = null,
    val country_code: String? = null,
    val country_flag: String? = null,
    val circuit_key: Long? = null,
    val circuit_short_name: String? = null,
    val circuit_image: String? = null,
    val date_start: String? = null,
    val date_end: String? = null,
    val year: Int? = null
)

@Serializable
data class OpenF1DriverDto(
    val session_key: Long? = null,
    val meeting_key: Long? = null,
    val driver_number: Int? = null,
    val broadcast_name: String? = null,
    val full_name: String? = null,
    val name_acronym: String? = null,
    val team_name: String? = null,
    val team_colour: String? = null,
    val first_name: String? = null,
    val last_name: String? = null,
    val headshot_url: String? = null,
    val country_code: String? = null
)

@Serializable
data class OpenF1LocationDto(
    val date: String? = null,
    val driver_number: Int? = null,
    val session_key: Long? = null,
    val x: Float? = null,
    val y: Float? = null,
    val z: Float? = null
)

@Serializable
data class OpenF1PositionDto(
    val date: String? = null,
    val driver_number: Int? = null,
    val meeting_key: Long? = null,
    val position: Int? = null,
    val session_key: Long? = null
)

@Serializable
data class OpenF1IntervalDto(
    val date: String? = null,
    val driver_number: Int? = null,
    val gap_to_leader: Float? = null,
    val interval: Float? = null,
    val session_key: Long? = null
)

@Serializable
data class OpenF1LapDto(
    val date_start: String? = null,
    val driver_number: Int? = null,
    val duration_sector_1: Float? = null,
    val duration_sector_2: Float? = null,
    val duration_sector_3: Float? = null,
    val is_pit_out_lap: Boolean? = null,
    val lap_duration: Float? = null,
    val lap_number: Int? = null,
    val session_key: Long? = null,
    val st_speed: Float? = null
)

@Serializable
data class OpenF1StintDto(
    val compound: String? = null,
    val driver_number: Int? = null,
    val lap_end: Int? = null,
    val lap_start: Int? = null,
    val session_key: Long? = null,
    val stint_number: Int? = null,
    val tyre_age_at_start: Int? = null
)

@Serializable
data class OpenF1WeatherDto(
    val air_temperature: Float? = null,
    val date: String? = null,
    val humidity: Float? = null,
    val pressure: Float? = null,
    val rainfall: Int? = null,
    val session_key: Long? = null,
    val track_temperature: Float? = null,
    val wind_direction: Int? = null,
    val wind_speed: Float? = null
)

@Serializable
data class OpenF1RaceControlDto(
    val category: String? = null,
    val date: String? = null,
    val driver_number: Int? = null,
    val flag: String? = null,
    val lap_number: Int? = null,
    val message: String? = null,
    val qualifying_phase: String? = null,
    val scope: String? = null,
    val sector: Int? = null,
    val session_key: Long? = null
)

@Serializable
data class OpenF1CarDataDto(
    val brake: Int? = null,
    val date: String? = null,
    val driver_number: Int? = null,
    val drs: Int? = null,
    val n_gear: Int? = null,
    val rpm: Int? = null,
    val session_key: Long? = null,
    val speed: Int? = null,
    val throttle: Int? = null
)

@Serializable
data class OpenF1TeamRadioDto(
    val date: String? = null,
    val driver_number: Int? = null,
    val recording_url: String? = null,
    val session_key: Long? = null
)
