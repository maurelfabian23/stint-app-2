package com.stint.core.database.room

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v2: per-part qualifying times and points in `session_results`. */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE session_results ADD COLUMN q1 TEXT")
        db.execSQL("ALTER TABLE session_results ADD COLUMN q2 TEXT")
        db.execSQL("ALTER TABLE session_results ADD COLUMN q3 TEXT")
        db.execSQL("ALTER TABLE session_results ADD COLUMN points REAL")
        // Rows cached without the new columns would never be fetched again: drop those that need them.
        db.execSQL("DELETE FROM session_results WHERE session_id IN ('qualy', 'sq', 'sprint')")
    }
}

/** v3: `race_documents` (race classification and lap-by-lap data, for offline use). */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `race_documents` (`season` TEXT NOT NULL, `round` INTEGER NOT NULL, " +
                "`kind` TEXT NOT NULL, `json` TEXT NOT NULL, `updated_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`season`, `round`, `kind`))"
        )
    }
}
