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
