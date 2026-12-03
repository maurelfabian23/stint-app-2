package com.stint.core.database.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Entities are an internal persistence detail: callers only ever see the pure domain models in
// :core:model (mapped in Mappers.kt).

@Entity(tableName = "driver_standings", indices = [Index("position")])
internal data class DriverStandingEntity(
    @PrimaryKey @ColumnInfo(name = "driver_id") val driverId: String,
    val position: Int,
    @ColumnInfo(name = "position_text") val positionText: String,
    val points: Float,
    val wins: Int,
    @ColumnInfo(name = "permanent_number") val permanentNumber: String,
    val code: String,
    @ColumnInfo(name = "given_name") val givenName: String,
    @ColumnInfo(name = "family_name") val familyName: String,
    val nationality: String,
    @ColumnInfo(name = "constructor_id") val constructorId: String,
    @ColumnInfo(name = "constructor_name") val constructorName: String,
    val poles: Int,
    @ColumnInfo(name = "headshot_url") val headshotUrl: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(tableName = "constructor_standings", indices = [Index("position")])
internal data class ConstructorStandingEntity(
    @PrimaryKey @ColumnInfo(name = "constructor_id") val constructorId: String,
    val position: Int,
    @ColumnInfo(name = "position_text") val positionText: String,
    val points: Float,
    val wins: Int,
    val name: String,
    val nationality: String,
    val poles: Int,
    @ColumnInfo(name = "logo_url") val logoUrl: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "grand_prix",
    primaryKeys = ["season", "round"],
    indices = [Index("race_date")]
)
internal data class GrandPrixEntity(
    val season: String,
    val round: String,
    @ColumnInfo(name = "race_name") val raceName: String,
    @ColumnInfo(name = "circuit_id") val circuitId: String,
    @ColumnInfo(name = "circuit_name") val circuitName: String,
    val locality: String,
    val country: String,
    @ColumnInfo(name = "flag_url") val flagUrl: String?,
    @ColumnInfo(name = "circuit_image_url") val circuitImageUrl: String?,
    @ColumnInfo(name = "race_date") val raceDate: String,
    @ColumnInfo(name = "race_time") val raceTime: String?,
    @ColumnInfo(name = "race_instant_epoch") val raceInstantEpochMs: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/** One row per session of a Grand Prix (replaces the old `sessions_json` column). */
@Entity(
    tableName = "grand_prix_session",
    primaryKeys = ["season", "round", "session_id"],
    foreignKeys = [
        ForeignKey(
            entity = GrandPrixEntity::class,
            parentColumns = ["season", "round"],
            childColumns = ["season", "round"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
internal data class GrandPrixSessionEntity(
    val season: String,
    val round: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    val name: String,
    @ColumnInfo(name = "short_name") val shortName: String,
    @ColumnInfo(name = "start_time_epoch") val startTimeEpochMs: Long?,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean,
    @ColumnInfo(name = "is_live") val isLive: Boolean,
    /** Keeps the order in which the API listed the sessions. */
    @ColumnInfo(name = "sort_order") val sortOrder: Int
)

@Entity(
    tableName = "last_race_summary",
    primaryKeys = ["race_name", "position"],
    indices = [Index("position")]
)
internal data class LastRaceEntity(
    @ColumnInfo(name = "race_name") val raceName: String,
    val position: Int,
    @ColumnInfo(name = "position_text") val positionText: String,
    val points: Float,
    val number: String,
    @ColumnInfo(name = "driver_id") val driverId: String,
    val code: String,
    @ColumnInfo(name = "given_name") val givenName: String,
    @ColumnInfo(name = "family_name") val familyName: String,
    val nationality: String,
    @ColumnInfo(name = "constructor_id") val constructorId: String,
    @ColumnInfo(name = "constructor_name") val constructorName: String,
    val status: String,
    val time: String?,
    @ColumnInfo(name = "fastest_lap_time") val fastestLapTime: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "session_results",
    primaryKeys = ["season", "round", "session_id", "position"]
)
internal data class SessionResultEntity(
    val season: String,
    val round: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    val position: Int,
    @ColumnInfo(name = "driver_number") val driverNumber: Int,
    val code: String,
    @ColumnInfo(name = "driver_name") val driverName: String,
    @ColumnInfo(name = "constructor_id") val constructorId: String,
    @ColumnInfo(name = "constructor_name") val constructorName: String,
    @ColumnInfo(name = "time_or_gap") val timeOrGap: String,
    @ColumnInfo(name = "best_lap_time") val bestLapTime: String?,
    val laps: Int,
    @ColumnInfo(name = "tyre_compound") val tyreCompound: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val q1: String?,
    val q2: String?,
    val q3: String?,
    val points: Float?
)

/** A whole API answer about one race, stored as JSON (read and written as a unit). */
@Entity(tableName = "race_documents", primaryKeys = ["season", "round", "kind"])
internal data class RaceDocumentEntity(
    val season: String,
    val round: Int,
    val kind: String,
    val json: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(tableName = "cache_metadata")
internal data class CacheMetadataEntity(
    @PrimaryKey @ColumnInfo(name = "cache_key") val cacheKey: String,
    @ColumnInfo(name = "last_sync_timestamp") val lastSyncTimestamp: Long,
    @ColumnInfo(name = "ttl_millis") val ttlMillis: Long
)
