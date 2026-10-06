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
