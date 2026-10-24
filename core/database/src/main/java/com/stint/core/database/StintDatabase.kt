package com.stint.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.stint.core.database.dao.CacheMetadataDao
import com.stint.core.database.dao.ConstructorStandingsDao
import com.stint.core.database.dao.DriverStandingsDao
import com.stint.core.database.dao.GrandPrixDao
import com.stint.core.database.dao.LastRaceSummaryDao
import com.stint.core.database.dao.SessionResultsDao

class StintDatabase internal constructor(
    private val helper: StintDatabaseHelper
) {

    private val writableDb: SQLiteDatabase by lazy { helper.writableDatabase }

    val driverStandingsDao: DriverStandingsDao = DriverStandingsDao { writableDb }
    val constructorStandingsDao: ConstructorStandingsDao = ConstructorStandingsDao { writableDb }
    val grandPrixDao: GrandPrixDao = GrandPrixDao { writableDb }
    val lastRaceSummaryDao: LastRaceSummaryDao = LastRaceSummaryDao { writableDb }
    val sessionResultsDao: SessionResultsDao = SessionResultsDao { writableDb }
    val cacheMetadataDao: CacheMetadataDao = CacheMetadataDao { writableDb }

    fun close() {
        helper.close()
    }

    companion object {
        @Volatile
        private var INSTANCE: StintDatabase? = null

        fun initialize(context: Context): StintDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: StintDatabase(
                    StintDatabaseHelper(context.applicationContext)
                ).also { INSTANCE = it }
            }
        }

        fun getInstance(): StintDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: error(
                    "StintDatabase has not been initialized. Call StintDatabase.initialize(context) in Application.onCreate()."
                )
            }
        }

        fun hasInstance(): Boolean = INSTANCE != null

        fun createInMemory(context: Context): StintDatabase {
            return StintDatabase(
                StintDatabaseHelper(context, null) // passing null name creates an in-memory SQLite database
            )
        }
    }
}
