package com.stint.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class StintDatabaseHelper(
    context: Context,
    name: String? = DATABASE_NAME
) : SQLiteOpenHelper(context, name, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        // 1. Driver Standings Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS driver_standings (
                driver_id TEXT PRIMARY KEY,
                position INTEGER NOT NULL,
                position_text TEXT NOT NULL,
                points REAL NOT NULL,
                wins INTEGER NOT NULL,
                permanent_number TEXT NOT NULL,
                code TEXT NOT NULL,
                given_name TEXT NOT NULL,
                family_name TEXT NOT NULL,
                nationality TEXT NOT NULL,
                constructor_id TEXT NOT NULL,
                constructor_name TEXT NOT NULL,
                poles INTEGER NOT NULL DEFAULT 0,
                headshot_url TEXT,
                updated_at INTEGER NOT NULL
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_driver_position ON driver_standings(position ASC);")

        // 2. Constructor Standings Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS constructor_standings (
                constructor_id TEXT PRIMARY KEY,
                position INTEGER NOT NULL,
                position_text TEXT NOT NULL,
                points REAL NOT NULL,
                wins INTEGER NOT NULL,
                name TEXT NOT NULL,
                nationality TEXT NOT NULL,
                poles INTEGER NOT NULL DEFAULT 0,
                logo_url TEXT,
                updated_at INTEGER NOT NULL
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_constructor_position ON constructor_standings(position ASC);")

        // 3. Grand Prix Calendar Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS grand_prix (
                season TEXT NOT NULL,
                round TEXT NOT NULL,
                race_name TEXT NOT NULL,
                circuit_id TEXT NOT NULL,
                circuit_name TEXT NOT NULL,
                locality TEXT NOT NULL,
                country TEXT NOT NULL,
                flag_url TEXT,
                circuit_image_url TEXT,
                race_date TEXT NOT NULL,
                race_time TEXT,
                race_instant_epoch INTEGER,
                sessions_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (season, round)
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_gp_race_date ON grand_prix(race_date ASC);")

        // 4. Last Race Summary Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS last_race_summary (
                race_name TEXT NOT NULL,
                position INTEGER NOT NULL,
                position_text TEXT NOT NULL,
                points REAL NOT NULL,
                number TEXT NOT NULL,
                driver_id TEXT NOT NULL,
                code TEXT NOT NULL,
                given_name TEXT NOT NULL,
                family_name TEXT NOT NULL,
                nationality TEXT NOT NULL,
                constructor_id TEXT NOT NULL,
                constructor_name TEXT NOT NULL,
                status TEXT NOT NULL,
                time TEXT,
                fastest_lap_time TEXT,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (race_name, driver_id)
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_last_race_position ON last_race_summary(position ASC);")

        // 5. Cache Metadata Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cache_metadata (
                cache_key TEXT PRIMARY KEY,
                last_sync_timestamp INTEGER NOT NULL,
                ttl_millis INTEGER NOT NULL
            );
            """.trimIndent()
        )

        // 6. Session Results Table
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS session_results (
                season TEXT NOT NULL,
                round TEXT NOT NULL,
                session_id TEXT NOT NULL,
                position INTEGER NOT NULL,
                driver_number INTEGER NOT NULL,
                code TEXT NOT NULL,
                driver_name TEXT NOT NULL,
                constructor_id TEXT NOT NULL,
                constructor_name TEXT NOT NULL,
                time_or_gap TEXT NOT NULL,
                best_lap_time TEXT,
                laps INTEGER NOT NULL,
                tyre_compound TEXT,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (season, round, session_id, driver_number)
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_session_results_pos ON session_results(season, round, session_id, position ASC);")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS session_results (
                    season TEXT NOT NULL,
                    round TEXT NOT NULL,
                    session_id TEXT NOT NULL,
                    position INTEGER NOT NULL,
                    driver_number INTEGER NOT NULL,
                    code TEXT NOT NULL,
                    driver_name TEXT NOT NULL,
                    constructor_id TEXT NOT NULL,
                    constructor_name TEXT NOT NULL,
                    time_or_gap TEXT NOT NULL,
                    best_lap_time TEXT,
                    laps INTEGER NOT NULL,
                    tyre_compound TEXT,
                    updated_at INTEGER NOT NULL,
                    PRIMARY KEY (season, round, session_id, driver_number)
                );
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_session_results_pos ON session_results(season, round, session_id, position ASC);")
        }
        if (oldVersion < 3) {
            // session_results is a pure cache. Version 2 could hold wrongly ordered qualifying
            // classifications (a one-off P2/P3 bug that was patched at read time), so drop them all
            // and let them be re-fetched from the API.
            db.execSQL("DELETE FROM session_results;")
        }
        if (oldVersion < 4) {
            // Before the "honest data" change the app could persist classifications that had been
            // generated locally when an API failed (and present them later as official results).
            // Drop everything: the cache is rebuilt exclusively from real API responses.
            db.execSQL("DELETE FROM session_results;")
        }
    }

    companion object {
        const val DATABASE_NAME = "stint.db"
        const val DATABASE_VERSION = 4
    }
}
