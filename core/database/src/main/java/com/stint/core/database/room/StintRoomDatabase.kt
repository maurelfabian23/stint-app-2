package com.stint.core.database.room

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local cache of API data. Everything here can be re-downloaded, so a schema change that cannot
 * be migrated is allowed to rebuild the cache rather than crash.
 */
@Database(
    entities = [
        DriverStandingEntity::class,
        ConstructorStandingEntity::class,
        GrandPrixEntity::class,
        GrandPrixSessionEntity::class,
        LastRaceEntity::class,
        SessionResultEntity::class,
        CacheMetadataEntity::class,
        RaceDocumentEntity::class
    ],
    version = 3,
    exportSchema = true
)
internal abstract class StintRoomDatabase : RoomDatabase() {
    abstract fun driverStandingsDao(): DriverStandingsRoomDao
    abstract fun constructorStandingsDao(): ConstructorStandingsRoomDao
    abstract fun grandPrixDao(): GrandPrixRoomDao
    abstract fun lastRaceDao(): LastRaceRoomDao
    abstract fun sessionResultsDao(): SessionResultsRoomDao
    abstract fun cacheMetadataDao(): CacheMetadataRoomDao
    abstract fun raceDocumentsDao(): RaceDocumentsRoomDao

    companion object {
        const val NAME = "stint_room.db"
        /** SQLite file of the previous (hand-written SQLiteOpenHelper) implementation. */
        const val LEGACY_NAME = "stint.db"
    }
}
