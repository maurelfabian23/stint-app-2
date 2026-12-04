package com.stint.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class JolpicaRaceResponse(
    val MRData: RaceMRData
)

@Serializable
data class RaceMRData(
    val RaceTable: RaceTableDto
)

@Serializable
data class RaceTableDto(
    val season: String? = null,
    val Races: List<RaceDto> = emptyList()
)

@Serializable
data class RaceDto(
    val season: String,
    val round: String,
    val url: String? = null,
    val raceName: String,
    val Circuit: CircuitDto? = null,
    val date: String,
    val time: String? = null,
    val FirstPractice: SessionTimeDto? = null,
    val SecondPractice: SessionTimeDto? = null,
    val ThirdPractice: SessionTimeDto? = null,
    val Qualifying: SessionTimeDto? = null,
    val Sprint: SessionTimeDto? = null,
    val SprintQualifying: SessionTimeDto? = null,
    /** What the 2023 calendar called the sprint qualifying. */
    val SprintShootout: SessionTimeDto? = null
)

@Serializable
data class CircuitDto(
    val circuitId: String,
    val url: String? = null,
    val circuitName: String,
    val Location: LocationDto? = null
)

@Serializable
data class LocationDto(
    val lat: String? = null,
    val long: String? = null,
    val locality: String? = null,
    val country: String? = null
)

@Serializable
data class SessionTimeDto(
    val date: String,
    val time: String? = null
)

@Serializable
data class JolpicaDriverStandingsResponse(
    val MRData: DriverStandingsMRData
)

@Serializable
data class DriverStandingsMRData(
    val StandingsTable: DriverStandingsTableDto
)

@Serializable
data class DriverStandingsTableDto(
    val season: String? = null,
    val StandingsLists: List<DriverStandingsListDto> = emptyList()
)

@Serializable
data class DriverStandingsListDto(
    val season: String? = null,
    val round: String? = null,
    val DriverStandings: List<DriverStandingDto> = emptyList()
)

@Serializable
data class DriverStandingDto(
    val position: String,
    val positionText: String? = null,
    val points: String,
    val wins: String,
    val Driver: DriverDto,
    val Constructors: List<ConstructorDto> = emptyList()
)

@Serializable
data class DriverDto(
    val driverId: String,
    val permanentNumber: String? = null,
    val code: String? = null,
    val url: String? = null,
    val givenName: String,
    val familyName: String,
    val dateOfBirth: String? = null,
    val nationality: String? = null
)

@Serializable
data class ConstructorDto(
    val constructorId: String,
    val url: String? = null,
    val name: String,
    val nationality: String? = null
)

@Serializable
data class JolpicaConstructorStandingsResponse(
    val MRData: ConstructorStandingsMRData
)

@Serializable
data class ConstructorStandingsMRData(
    val StandingsTable: ConstructorStandingsTableDto
)

@Serializable
data class ConstructorStandingsTableDto(
    val season: String? = null,
    val StandingsLists: List<ConstructorStandingsListDto> = emptyList()
)

@Serializable
data class ConstructorStandingsListDto(
    val season: String? = null,
    val round: String? = null,
    val ConstructorStandings: List<ConstructorStandingDto> = emptyList()
)

@Serializable
data class ConstructorStandingDto(
    val position: String,
    val positionText: String? = null,
    val points: String,
    val wins: String,
    val Constructor: ConstructorDto
)

@Serializable
data class JolpicaResultsResponse(
    val MRData: ResultsMRData
)

@Serializable
data class ResultsMRData(
    val RaceTable: ResultsRaceTableDto
)

@Serializable
data class ResultsRaceTableDto(
    val season: String? = null,
    val round: String? = null,
    val Races: List<ResultRaceDto> = emptyList()
)

@Serializable
data class ResultRaceDto(
    val season: String,
    val round: String,
    val raceName: String,
    val Circuit: CircuitDto? = null,
    val date: String,
    val time: String? = null,
    val Results: List<ResultItemDto> = emptyList()
)

@Serializable
data class ResultItemDto(
    val number: String? = null,
    val position: String,
    val positionText: String? = null,
    val points: String? = null,
    val Driver: DriverDto,
    val Constructor: ConstructorDto? = null,
    val grid: String? = null,
    val laps: String? = null,
    val status: String? = null,
    val Time: ResultTimeDto? = null,
    val FastestLap: FastestLapDto? = null
)

@Serializable
data class ResultTimeDto(
    val millis: String? = null,
    val time: String? = null
)

@Serializable
data class FastestLapDto(
    val rank: String? = null,
    val lap: String? = null,
    val Time: FastestLapTimeDto? = null
)

@Serializable
data class FastestLapTimeDto(
    val time: String? = null
)

@Serializable
data class JolpicaQualifyingResponse(
    val MRData: QualifyingMRData
)

@Serializable
data class QualifyingMRData(
    val RaceTable: QualifyingRaceTableDto
)

@Serializable
data class QualifyingRaceTableDto(
    val season: String? = null,
    val Races: List<QualifyingRaceDto> = emptyList()
)

@Serializable
data class QualifyingRaceDto(
    val season: String? = null,
    val round: String? = null,
    val raceName: String? = null,
    val QualifyingResults: List<QualifyingResultItemDto> = emptyList()
)

@Serializable
data class QualifyingResultItemDto(
    val number: String? = null,
    val position: String? = null,
    val Driver: DriverDto? = null,
    val Constructor: ConstructorDto? = null,
    val Q1: String? = null,
    val Q2: String? = null,
    val Q3: String? = null
)

@Serializable
data class JolpicaSprintResponse(
    val MRData: SprintMRData
)

@Serializable
data class SprintMRData(
    val RaceTable: SprintRaceTableDto
)

@Serializable
data class SprintRaceTableDto(
    val season: String? = null,
    val round: String? = null,
    val Races: List<SprintRaceDto> = emptyList()
)

@Serializable
data class SprintRaceDto(
    val season: String,
    val round: String,
    val raceName: String? = null,
    val SprintResults: List<ResultItemDto> = emptyList()
)



@Serializable
data class JolpicaLapsResponse(val MRData: LapsMRData)

@Serializable
data class LapsMRData(val total: String, val RaceTable: LapsRaceTableDto)

@Serializable
data class LapsRaceTableDto(val Races: List<LapsRaceDto> = emptyList())

@Serializable
data class LapsRaceDto(val Laps: List<JolpicaLapDto> = emptyList())

@Serializable
data class JolpicaLapDto(val number: String, val Timings: List<LapTimingDto> = emptyList())

@Serializable
data class LapTimingDto(val driverId: String, val position: String? = null)

@Serializable
data class JolpicaPitStopsResponse(val MRData: PitStopsMRData)

@Serializable
data class PitStopsMRData(val total: String, val RaceTable: PitStopsRaceTableDto)

@Serializable
data class PitStopsRaceTableDto(val Races: List<PitStopsRaceDto> = emptyList())

@Serializable
data class PitStopsRaceDto(val PitStops: List<PitStopDto> = emptyList())

@Serializable
data class PitStopDto(val driverId: String, val lap: String)
