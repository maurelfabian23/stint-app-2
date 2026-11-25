package com.stint.core.network.dto

import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CarTelemetry
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.RaceControlEvent
import com.stint.core.model.SectorColor
import com.stint.core.model.SessionType
import com.stint.core.model.TrackWeather
import com.stint.core.model.TyreCompound
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Flexible serializer that can deserialize a timing value whether it arrives as:
 * - null
 * - a raw primitive string (e.g. "+1.234", "LEADER")
 * - a primitive number (e.g. 1.234)
 * - an object with "Value" or "value" (official SignalR / f1-livetiming-api convention e.g. {"Value": "LEADER"})
 */
object FlexibleTimingStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("FlexibleTimingString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return try {
            decoder.decodeString()
        } catch (e: Exception) {
            null
        }
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.contentOrNull
            is JsonObject -> {
                element["Value"]?.jsonPrimitive?.contentOrNull
                    ?: element["value"]?.jsonPrimitive?.contentOrNull
            }
            else -> null
        }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

/**
 * Flexible serializer for numeric values that might arrive as int, float, string, or object {"Value": 1}.
 */
object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val jsonDecoder = decoder as? JsonDecoder ?: return try {
            decoder.decodeInt()
        } catch (e: Exception) {
            0
        }
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> element.contentOrNull?.toIntOrNull() ?: 0
            is JsonObject -> {
                element["Value"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: element["value"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: 0
            }
            else -> 0
        }
    }

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }
}

/**
 * Top-level snapshot or live update payload from f1-livetiming-api relay server,
 * supporting both aggregated format and native PascalCase SignalR format.
 */
@Serializable
data class RelayLiveSessionDto(
    @SerialName("session_key") val sessionKey: Long? = null,
    @SerialName("session_name") val sessionName: String? = null,
    @SerialName("session_type") val sessionType: String? = null,
    @SerialName("race_status") val raceStatus: String? = null,
    @SerialName("lap_or_time") val lapOrTimeString: String? = null,
    @SerialName("current_lap") val currentLap: Int? = null,
    @SerialName("total_laps") val totalLaps: Int? = null,
    @SerialName("remaining_time_seconds") val remainingTimeSeconds: Long? = null,
    @SerialName("is_finished") val isFinished: Boolean? = null,
    @SerialName("weather") val weather: RelayWeatherDto? = null,
    @SerialName("drivers") val drivers: List<RelayDriverTimingDto> = emptyList(),
    @SerialName("car_positions") val carPositions: Map<String, RelayCarPositionDto> = emptyMap(),
    @SerialName("race_control") val raceControl: List<RelayRaceControlDto> = emptyList(),
    // Native f1-livetiming-api SignalR /api/standings structure
    @SerialName("Leaderboard") val leaderboard: List<String>? = null,
    @SerialName("Lines") val lines: Map<String, RelayStandingLineDto>? = null,
    @SerialName("SessionName") val pascalSessionName: String? = null,
    @SerialName("RaceStatus") val pascalRaceStatus: String? = null
)

/**
 * Native Standing Line emitted by julesr0y/f1-livetiming-api (/api/standings).
 */
@Serializable
data class RelayStandingLineDto(
    @SerialName("RacingNumber") val racingNumber: String? = null,
    @SerialName("Position") @Serializable(with = FlexibleIntSerializer::class) val position: Int = 0,
    @SerialName("GapToLeader") @Serializable(with = FlexibleTimingStringSerializer::class) val gapToLeader: String? = null,
    @SerialName("IntervalToPositionAhead") @Serializable(with = FlexibleTimingStringSerializer::class) val intervalToAhead: String? = null,
    @SerialName("BestLapTime") @Serializable(with = FlexibleTimingStringSerializer::class) val bestLapTime: String? = null,
    @SerialName("LastLapTime") @Serializable(with = FlexibleTimingStringSerializer::class) val lastLapTime: String? = null,
    @SerialName("InPit") val inPit: Boolean = false,
    @SerialName("PitOut") val pitOut: Boolean = false,
    @SerialName("Stopped") val stopped: Boolean = false,
    @SerialName("Retired") val retired: Boolean = false,
    @SerialName("NumberOfLaps") val numberOfLaps: Int? = null,
    @SerialName("Sectors") val sectors: JsonElement? = null,
    @SerialName("Speeds") val speeds: JsonElement? = null,
    @SerialName("Tla") val tla: String? = null,
    @SerialName("FullName") val fullName: String? = null,
    @SerialName("Team") val team: String? = null,
    @SerialName("TyreCompound") val tyreCompound: String? = null,
    @SerialName("TyreLaps") val tyreLaps: Int? = null
)

@Serializable
data class RelayWeatherDto(
    @SerialName("air_temp") val airTemp: Float? = null,
    @SerialName("track_temp") val trackTemp: Float? = null,
    @SerialName("humidity") val humidity: Float? = null,
    @SerialName("rainfall") val rainfall: Boolean = false,
    @SerialName("wind_speed") val windSpeed: Float? = null
)

@Serializable
data class RelayDriverTimingDto(
    @SerialName("position") val position: Int = 0,
    @SerialName("position_diff") val positionDiff: Int = 0,
    @SerialName("driver_number") val driverNumber: Int = 0,
    @SerialName("code") val code: String = "",
    @SerialName("first_name") val firstName: String = "",
    @SerialName("last_name") val lastName: String = "",
    @SerialName("constructor_id") val constructorId: String = "",
    @SerialName("constructor_name") val constructorName: String = "",
    @SerialName("gap_to_leader") @Serializable(with = FlexibleTimingStringSerializer::class) val gapToLeader: String? = null,
    @SerialName("interval_to_ahead") @Serializable(with = FlexibleTimingStringSerializer::class) val intervalToAhead: String? = null,
    @SerialName("last_lap_time") @Serializable(with = FlexibleTimingStringSerializer::class) val lastLapTime: String? = null,
    @SerialName("best_lap_time") @Serializable(with = FlexibleTimingStringSerializer::class) val bestLapTime: String? = null,
    @SerialName("s1_time") @Serializable(with = FlexibleTimingStringSerializer::class) val s1Time: String? = null,
    @SerialName("s2_time") @Serializable(with = FlexibleTimingStringSerializer::class) val s2Time: String? = null,
    @SerialName("s3_time") @Serializable(with = FlexibleTimingStringSerializer::class) val s3Time: String? = null,
    @SerialName("s1_color") val s1Color: String? = null,
    @SerialName("s2_color") val s2Color: String? = null,
    @SerialName("s3_color") val s3Color: String? = null,
    @SerialName("tyre_compound") val tyreCompound: String? = null,
    @SerialName("tyre_laps") val tyreLaps: Int = 0,
    @SerialName("in_pit") val inPit: Boolean = false,
    @SerialName("is_out") val isOut: Boolean = false,
    @SerialName("is_dnf") val isDnf: Boolean = false,
    @SerialName("current_lap") val currentLap: Int = 0,
    @SerialName("speed") val speed: Int? = null,
    @SerialName("rpm") val rpm: Int? = null,
    @SerialName("gear") val gear: Int? = null,
    @SerialName("throttle") val throttle: Float? = null,
    @SerialName("brake") val brake: Float? = null,
    @SerialName("drs") val drs: Boolean? = null
)

@Serializable
data class RelayCarPositionDto(
    @SerialName("driver_number") val driverNumber: Int = 0,
    @SerialName("x") val x: Float = 0f,
    @SerialName("y") val y: Float = 0f,
    @SerialName("z") val z: Float = 0f,
    @SerialName("normalized_x") val normalizedX: Float = 0f,
    @SerialName("normalized_y") val normalizedY: Float = 0f
)

@Serializable
data class RelayRaceControlDto(
    @SerialName("category") val category: String = "",
    @SerialName("flag") val flag: String? = null,
    @SerialName("message") val message: String = "",
    @SerialName("scope") val scope: String? = null,
    @SerialName("sector") val sector: Int? = null,
    @SerialName("time") val time: String? = null
)

private data class DriverMetadata(
    val driverNumber: Int,
    val code: String,
    val firstName: String,
    val lastName: String,
    val constructorId: String,
    val constructorName: String
)

private val GRID_2026_METADATA = mapOf(
    1 to DriverMetadata(1, "VER", "Max", "Verstappen", "red_bull", "Red Bull Racing"),
    3 to DriverMetadata(3, "VER", "Max", "Verstappen", "red_bull", "Red Bull Racing"),
    4 to DriverMetadata(4, "NOR", "Lando", "Norris", "mclaren", "McLaren"),
    5 to DriverMetadata(5, "BOR", "Gabriel", "Bortoleto", "audi", "Audi"),
    6 to DriverMetadata(6, "HAD", "Isack", "Hadjar", "rb", "Racing Bulls"),
    7 to DriverMetadata(7, "DOO", "Jack", "Doohan", "alpine", "Alpine"),
    10 to DriverMetadata(10, "GAS", "Pierre", "Gasly", "alpine", "Alpine"),
    11 to DriverMetadata(11, "PER", "Sergio", "Pérez", "cadillac", "Cadillac"),
    12 to DriverMetadata(12, "ANT", "Andrea Kimi", "Antonelli", "mercedes", "Mercedes"),
    14 to DriverMetadata(14, "ALO", "Fernando", "Alonso", "aston_martin", "Aston Martin"),
    16 to DriverMetadata(16, "LEC", "Charles", "Leclerc", "ferrari", "Ferrari"),
    18 to DriverMetadata(18, "STR", "Lance", "Stroll", "aston_martin", "Aston Martin"),
    22 to DriverMetadata(22, "TSU", "Yuki", "Tsunoda", "rb", "Racing Bulls"),
    23 to DriverMetadata(23, "ALB", "Alexander", "Albon", "williams", "Williams"),
    27 to DriverMetadata(27, "HUL", "Nico", "Hülkenberg", "audi", "Audi"),
    30 to DriverMetadata(30, "LAW", "Liam", "Lawson", "rb", "Racing Bulls"),
    31 to DriverMetadata(31, "OCO", "Esteban", "Ocon", "haas", "Haas"),
    44 to DriverMetadata(44, "HAM", "Lewis", "Hamilton", "ferrari", "Ferrari"),
    55 to DriverMetadata(55, "SAI", "Carlos", "Sainz", "williams", "Williams"),
    63 to DriverMetadata(63, "RUS", "George", "Russell", "mercedes", "Mercedes"),
    77 to DriverMetadata(77, "BOT", "Valtteri", "Bottas", "cadillac", "Cadillac"),
    81 to DriverMetadata(81, "PIA", "Oscar", "Piastri", "mclaren", "McLaren"),
    87 to DriverMetadata(87, "BEA", "Oliver", "Bearman", "haas", "Haas")
)

/**
 * Mapping functions to domain models.
 */
fun RelayLiveSessionDto.toDomain(): LiveSessionData {
    val effectiveStatusStr = (raceStatus ?: pascalRaceStatus)?.uppercase()
    val parsedStatus = when (effectiveStatusStr) {
        "SAFETY_CAR", "SC" -> LiveTimingStatus.SAFETY_CAR
        "VIRTUAL_SAFETY_CAR", "VSC" -> LiveTimingStatus.VIRTUAL_SAFETY_CAR
        "RED" -> LiveTimingStatus.RED
        "YELLOW", "YELLOW_SECTOR" -> LiveTimingStatus.YELLOW_SECTOR
        "CHEQUERED", "FINISHED" -> LiveTimingStatus.CHEQUERED
        else -> LiveTimingStatus.GREEN
    }

    val parsedSessionType = when (sessionType?.uppercase()) {
        "PRACTICE" -> SessionType.PRACTICE
        "QUALIFYING" -> SessionType.QUALIFYING
        "SPRINT" -> SessionType.SPRINT
        else -> SessionType.RACE
    }

    val mappedDrivers: List<DriverLiveTiming> = if (drivers.isNotEmpty()) {
        drivers.map { d ->
            val meta = GRID_2026_METADATA[d.driverNumber]
            val s1Col = parseSectorColor(d.s1Color)
            val s2Col = parseSectorColor(d.s2Color)
            val s3Col = parseSectorColor(d.s3Color)
            val compound = parseCompound(d.tyreCompound)

            val telemetry = if (d.speed != null || d.rpm != null) {
                CarTelemetry(
                    speed = d.speed ?: 0,
                    rpm = d.rpm ?: 0,
                    gear = d.gear ?: 0,
                    throttle = d.throttle ?: 0f,
                    brake = d.brake ?: 0f,
                    drs = d.drs ?: false
                )
            } else null

            DriverLiveTiming(
                position = d.position,
                positionDiff = d.positionDiff,
                driverNumber = d.driverNumber,
                code = d.code.ifBlank { meta?.code ?: "${d.driverNumber}" },
                firstName = d.firstName.ifBlank { meta?.firstName ?: "Piloto" },
                familyName = d.lastName.ifBlank { meta?.lastName ?: "${d.driverNumber}" },
                constructorId = d.constructorId.ifBlank { meta?.constructorId ?: "unknown" },
                constructorName = d.constructorName.ifBlank { meta?.constructorName ?: "Constructor" },
                gapToLeader = d.gapToLeader,
                intervalToAhead = d.intervalToAhead,
                lastLapTime = d.lastLapTime,
                bestLapTime = d.bestLapTime,
                s1Time = d.s1Time,
                s2Time = d.s2Time,
                s3Time = d.s3Time,
                s1Color = s1Col,
                s2Color = s2Col,
                s3Color = s3Col,
                tyreCompound = compound,
                tyreLaps = d.tyreLaps,
                inPit = d.inPit,
                isOut = d.isOut,
                isDnf = d.isDnf,
                currentLap = d.currentLap,
                lapsCompleted = d.currentLap,
                telemetry = telemetry
            )
        }
    } else if (!lines.isNullOrEmpty()) {
        val orderedKeys = leaderboard ?: lines.keys.sortedBy { lines[it]?.position ?: 99 }
        orderedKeys.mapIndexedNotNull { index, key ->
            val line = lines[key] ?: return@mapIndexedNotNull null
            val num = line.racingNumber?.toIntOrNull() ?: key.toIntOrNull() ?: (index + 1)
            val meta = GRID_2026_METADATA[num]

            DriverLiveTiming(
                position = if (line.position > 0) line.position else (index + 1),
                positionDiff = 0,
                driverNumber = num,
                code = line.tla ?: meta?.code ?: "$num",
                firstName = meta?.firstName ?: "Piloto",
                familyName = meta?.lastName ?: (line.fullName ?: "$num"),
                constructorId = meta?.constructorId ?: (line.team?.lowercase()?.replace(" ", "_") ?: "unknown"),
                constructorName = line.team ?: meta?.constructorName ?: "Constructor",
                gapToLeader = line.gapToLeader,
                intervalToAhead = line.intervalToAhead,
                lastLapTime = line.lastLapTime,
                bestLapTime = line.bestLapTime,
                s1Time = null,
                s2Time = null,
                s3Time = null,
                s1Color = SectorColor.INACTIVE,
                s2Color = SectorColor.INACTIVE,
                s3Color = SectorColor.INACTIVE,
                tyreCompound = parseCompound(line.tyreCompound),
                tyreLaps = line.tyreLaps ?: 0,
                inPit = line.inPit,
                isOut = line.pitOut,
                isDnf = line.retired || line.stopped,
                currentLap = line.numberOfLaps ?: 0,
                lapsCompleted = line.numberOfLaps ?: 0,
                telemetry = null
            )
        }
    } else {
        emptyList()
    }

    val mappedPositions = carPositions.mapNotNull { (key, pos) ->
        val driverNum = pos.driverNumber.takeIf { it > 0 } ?: key.toIntOrNull() ?: return@mapNotNull null
        driverNum to CarPositionPoint(
            driverNumber = driverNum,
            x = pos.x,
            y = pos.y,
            z = pos.z,
            normalizedX = pos.normalizedX,
            normalizedY = pos.normalizedY
        )
    }.toMap()

    val mappedWeather = weather?.let {
        TrackWeather(
            airTemp = it.airTemp,
            trackTemp = it.trackTemp,
            humidity = it.humidity,
            rainfall = it.rainfall,
            windSpeed = it.windSpeed
        )
    }

    val mappedRaceControl = raceControl.map {
        RaceControlEvent(
            category = it.category,
            flag = it.flag,
            message = it.message,
            scope = it.scope,
            sector = it.sector,
            time = it.time
        )
    }

    val effectiveSessionName = sessionName ?: pascalSessionName ?: "Sesión en Vivo"

    return LiveSessionData(
        sessionKey = sessionKey ?: 0L,
        sessionName = effectiveSessionName,
        raceStatus = parsedStatus,
        // No invented total: "/ total" only when the relay sent it.
        lapOrTimeString = lapOrTimeString
            ?: currentLap?.let { lap -> "VUELTA $lap" + (totalLaps?.let { " / $it" } ?: "") }
            ?: "EN VIVO",
        weather = mappedWeather,
        drivers = mappedDrivers,
        carPositions = mappedPositions,
        raceControl = mappedRaceControl,
        sessionType = parsedSessionType,
        totalLaps = totalLaps,
        isSessionFinished = isFinished ?: (parsedStatus == LiveTimingStatus.CHEQUERED),
        remainingTimeSeconds = remainingTimeSeconds,
        currentLap = currentLap
    )
}

private fun parseSectorColor(color: String?): SectorColor = when (color?.uppercase()) {
    "PURPLE" -> SectorColor.PURPLE
    "GREEN" -> SectorColor.GREEN
    "YELLOW" -> SectorColor.YELLOW
    else -> SectorColor.INACTIVE
}

private fun parseCompound(compound: String?): TyreCompound = when (compound?.uppercase()) {
    "SOFT" -> TyreCompound.SOFT
    "MEDIUM" -> TyreCompound.MEDIUM
    "HARD" -> TyreCompound.HARD
    "INTERMEDIATE", "INTER" -> TyreCompound.INTERMEDIATE
    "WET" -> TyreCompound.WET
    else -> TyreCompound.UNKNOWN
}
