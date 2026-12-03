package com.stint.core.database

import android.content.Context
import androidx.room.Room
import com.stint.core.database.dao.CacheMetadataDao
import com.stint.core.database.dao.ConstructorStandingsDao
import com.stint.core.database.dao.DriverStandingsDao
import com.stint.core.database.dao.GrandPrixDao
import com.stint.core.database.dao.LastRaceSummaryDao
import com.stint.core.database.dao.RaceDocumentsDao
import com.stint.core.database.dao.SessionResultsDao
import com.stint.core.database.room.MIGRATION_1_2
import com.stint.core.database.room.MIGRATION_2_3
import com.stint.core.database.room.StintRoomDatabase

/**
 * Local cache of API data (Room). Obtained through Hilt (`DatabaseModule`), one instance per app.
 *
 * The DAOs return and accept pure domain models; entities never leave this module.
 */
class StintDatabase internal constructor(
    private val room: StintRoomDatabase
) {

    val driverStandingsDao: DriverStandingsDao = DriverStandingsDao(room.driverStandingsDao())
    val constructorStandingsDao: ConstructorStandingsDao = ConstructorStandingsDao(room.constructorStandingsDao())
    val grandPrixDao: GrandPrixDao = GrandPrixDao(room.grandPrixDao())
    val lastRaceSummaryDao: LastRaceSummaryDao = LastRaceSummaryDao(room.lastRaceDao())
    val sessionResultsDao: SessionResultsDao = SessionResultsDao(room.sessionResultsDao())
    val cacheMetadataDao: CacheMetadataDao = CacheMetadataDao(room.cacheMetadataDao())
    val raceDocumentsDao: RaceDocumentsDao = RaceDocumentsDao(room.raceDocumentsDao())

    fun close() {
        room.close()
    }

    companion object {
        @Volatile
        private var INSTANCE: StintDatabase? = null

        fun initialize(context: Context): StintDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }
        }

        internal fun build(context: Context): StintDatabase {
            // The previous hand-written SQLite cache lived in another file. It only held re-downloadable
            // API data (and, until the "honest data" change, possibly generated rows), so it is dropped.
            context.deleteDatabase(StintRoomDatabase.LEGACY_NAME)

            val room = Room.databaseBuilder(context, StintRoomDatabase::class.java, StintRoomDatabase.NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                // Pure cache: if a future schema change has no migration, rebuild instead of crashing.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
            return StintDatabase(room)
        }

        fun getInstance(): StintDatabase {
            return INSTANCE ?: error(
                "StintDatabase has not been created yet. Inject it with Hilt, or call StintDatabase.initialize(context)."
            )
        }

        fun hasInstance(): Boolean = INSTANCE != null

        /** In-memory database for tests (main-thread queries allowed). Not shared with [initialize]. */
        fun createInMemory(context: Context): StintDatabase {
            val room = Room.inMemoryDatabaseBuilder(context, StintRoomDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            return StintDatabase(room)
        }
    }
}
