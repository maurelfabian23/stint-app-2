package com.stint.core.model

/**
 * Session status for live timing (flags, safety car status, track conditions).
 */
enum class LiveTimingStatus {
    GREEN,
    YELLOW_SECTOR,
    SAFETY_CAR,
    VIRTUAL_SAFETY_CAR,
    RED,
    CHEQUERED
}

/**
 * Sector timing indicator colors.
 */
enum class SectorColor {
    PURPLE,  // Fastest overall sector in the session
    GREEN,   // Personal best sector for the driver
    YELLOW,  // Normal/slower sector
    INACTIVE // Sector not yet recorded or invalid
}

/**
 * Formula 1 tyre compounds.
 */
enum class TyreCompound {
    SOFT,
    MEDIUM,
    HARD,
    INTERMEDIATE,
    WET,
    UNKNOWN
}

/**
 * 2D/3D track coordinates for car positions.
 */
data class CarPositionPoint(
    val driverNumber: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val normalizedX: Float = 0f,
    val normalizedY: Float = 0f
)

/**
 * Real-time car telemetry data (speed, RPM, gear, throttle, brake, DRS).
 */
data class CarTelemetry(
    val speed: Int,
    val rpm: Int,
    val gear: Int,
    val throttle: Float,
    val brake: Float,
    val drs: Boolean
)

/**
 * Recorded team radio communication clip.
 */
data class TeamRadioClip(
    val driverNumber: Int,
    val audioUrl: String,
    val date: String,
    val transcript: String? = null
)

/**
 * Official race control messages, flags and safety announcements.
 */
data class RaceControlEvent(
    val category: String,
    val flag: String?,
    val message: String,
    val scope: String?,
    val sector: Int?,
    val time: String?
)

/**
 * Track and ambient weather condition measurements.
 */
data class TrackWeather(
    val airTemp: Float?,
    val trackTemp: Float?,
    val humidity: Float?,
    val rainfall: Boolean,
    val windSpeed: Float?
)

/**
 * Live timing state for an individual driver in the session.
 */
data class DriverLiveTiming(
    val position: Int,
    val positionDiff: Int = 0,
    val driverNumber: Int,
    val code: String,
    val firstName: String,
    val familyName: String,
    val constructorId: String,
    val constructorName: String,
    val gapToLeader: String?,
    val intervalToAhead: String?,
    val lastLapTime: String?,
    val bestLapTime: String?,
    val s1Time: String?,
    val s2Time: String?,
    val s3Time: String?,
    val s1Color: SectorColor = SectorColor.INACTIVE,
    val s2Color: SectorColor = SectorColor.INACTIVE,
    val s3Color: SectorColor = SectorColor.INACTIVE,
    val tyreCompound: TyreCompound = TyreCompound.UNKNOWN,
    val tyreLaps: Int = 0,
    val inPit: Boolean = false,
    val isOut: Boolean = false,
    val isDnf: Boolean = false,
    val currentLap: Int = 0,
    val lapsCompleted: Int = currentLap,
    val telemetry: CarTelemetry? = null
) {
    val fullName: String get() = "$firstName $familyName"
}

/**
 * Type of Formula 1 weekend session.
 */
enum class SessionType {
    PRACTICE,
    QUALIFYING,
    SPRINT,
    RACE
}

/**
 * Single row representation in a session result classification table.
 */
data class SessionResultRow(
    val position: Int,
    val driverNumber: Int,
    val code: String,
    val driverName: String,
    val constructorId: String,
    val constructorName: String,
    val timeOrGap: String,
    val bestLapTime: String?,
    val laps: Int,
    val tyreCompound: TyreCompound? = null,
    /** Best time of each qualifying part; `null` outside qualifying or when the driver set none. */
    val q1: String? = null,
    val q2: String? = null,
    val q3: String? = null,
    /** Championship points scored in a race or sprint; `null` when the source does not say. */
    val points: Float? = null
) {
    companion object {
        /**
         * Marker stored in [timeOrGap] (and in the SQLite cache) when a driver set no valid lap.
         * The UI shows its own localized text for it; never display the marker directly.
         */
        const val NO_TIME = "SIN TIEMPO"
    }
}

/**
 * Aggregate model containing comprehensive live session data.
 */
data class LiveSessionData(
    val sessionKey: Long,
    val sessionName: String,
    val raceStatus: LiveTimingStatus,
    /** Pre-formatted progress text from the source (legacy, not localized). The UI builds its own from [currentLap]. */
    val lapOrTimeString: String,
    val weather: TrackWeather?,
    val drivers: List<DriverLiveTiming>,
    val carPositions: Map<Int, CarPositionPoint>,
    val raceControl: List<RaceControlEvent>,
    val sessionType: SessionType = SessionType.RACE,
    val totalLaps: Int? = null,
    val isSessionFinished: Boolean = (raceStatus == LiveTimingStatus.CHEQUERED),
    val remainingTimeSeconds: Long? = null,
    /** Leader's current lap in races/sprints; `null` when not applicable or unknown. */
    val currentLap: Int? = null
)

/**
 * Real-time connection status with the live timing stream.
 */
enum class RealtimeConnectionState {
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED
}

/**
 * Detailed tyre compound information and stint age.
 */
data class TyreInfo(
    val compound: TyreCompound,
    val laps: Int,
    val isNew: Boolean = false
)

/**
 * Race Control state machine summary including flags, messages and safety car status.
 */
data class RaceControlStatus(
    val status: LiveTimingStatus,
    val lapOrTimeString: String,
    val weather: TrackWeather?,
    val activeFlag: String? = null,
    val flagScope: String? = null,
    val sector: Int? = null,
    val latestMessage: String? = null,
    val isSafetyCarActive: Boolean = false,
    val isVirtualSafetyCarActive: Boolean = false
)

/**
 * Grand Prix session schedule item with local formatted timing.
 */
data class SessionSchedule(
    val id: String,
    val name: String,
    val shortName: String,
    val startTime: java.time.Instant?,
    val localTimeFormatted: String = "",
    val sessionType: SessionType = SessionType.PRACTICE,
    val isCompleted: Boolean = false,
    val isLiveNow: Boolean = false
) {
    fun toSession(): Session = Session(
        id = id,
        name = name,
        shortName = shortName,
        startTime = startTime,
        isCompleted = isCompleted,
        isLive = isLiveNow
    )
}

/**
 * Circuit layout and technical specifications.
 */
data class CircuitSpecs(
    val lengthKm: String,
    val turns: Int,
    val drsZones: Int,
    val lapRecord: String,
    val recordDriver: String,
    val recordYear: String = "2024"
)

/**
 * Alias for DriverLiveTiming to support both DriverTiming and DriverLiveTiming nomenclature.
 */
typealias DriverTiming = DriverLiveTiming

