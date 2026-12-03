package com.stint.core.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.stint.core.database.room.StintRoomDatabase
import com.stint.core.model.RaceLapData
import com.stint.core.model.SessionResultRow
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Opens a real v1 database (built from the exported schema) with the current code. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun createVersion1(insert: (android.database.sqlite.SQLiteDatabase) -> Unit) {
        val schema = JSONObject(File("schemas/${StintRoomDatabase::class.java.name}/1.json").readText())
            .getJSONObject("database")
        val db = context.openOrCreateDatabase(StintRoomDatabase.NAME, Context.MODE_PRIVATE, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            fun sql(raw: String) = raw.replace("\${TABLE_NAME}", table)
            db.execSQL(sql(entity.getString("createSql")))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) db.execSQL(sql(indices.getJSONObject(j).getString("createSql")))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        insert(db)
        db.version = 1
        db.close()
    }

    @Test
    fun migrationFrom1_addsRaceDocuments() {
        createVersion1 { }

        offMainThread {
            val migrated = StintDatabase.build(context)
            try {
                val laps = RaceLapData(positions = mapOf("norris" to listOf(2, 1)), pitLaps = mapOf("norris" to listOf(1)))
                migrated.raceDocumentsDao.saveLapData("2026", 1, laps)
                assertEquals(laps, migrated.raceDocumentsDao.getLapData("2026", 1))
            } finally {
                migrated.close()
                context.deleteDatabase(StintRoomDatabase.NAME)
            }
        }
    }

    @Test
    fun migration1To2_keepsPracticeRows_dropsThoseMissingTheNewColumns() {
        createVersion1 { db ->
            for (sessionId in listOf("fp1", "qualy", "sprint")) {
                db.execSQL(
                    "INSERT INTO session_results (season, round, session_id, position, driver_number, code, " +
                        "driver_name, constructor_id, constructor_name, time_or_gap, best_lap_time, laps, " +
                        "tyre_compound, updated_at) VALUES ('2026', '1', ?, 1, 4, 'NOR', 'Lando Norris', " +
                        "'mclaren', 'McLaren', '1:20.000', '1:20.000', 20, NULL, 0)",
                    arrayOf(sessionId)
                )
            }
        }

        // Like the app, the test queries off the main thread (the production builder forbids the opposite).
        offMainThread {
            val migrated = StintDatabase.build(context)
            try {
                val practice = migrated.sessionResultsDao.getSessionResults("2026", "1", "fp1")
                assertEquals(listOf("NOR"), practice.map { it.code })
                assertTrue(migrated.sessionResultsDao.getSessionResults("2026", "1", "qualy").isEmpty())
                assertTrue(migrated.sessionResultsDao.getSessionResults("2026", "1", "sprint").isEmpty())

                val row = SessionResultRow(
                    position = 1, driverNumber = 4, code = "NOR", driverName = "Lando Norris",
                    constructorId = "mclaren", constructorName = "McLaren", timeOrGap = "1:18.000",
                    bestLapTime = "1:18.000", laps = 0, q1 = "1:19.000", q2 = "1:18.500", q3 = "1:18.000",
                    points = 8f
                )
                migrated.sessionResultsDao.saveSessionResults("2026", "1", "qualy", listOf(row))
                assertEquals(listOf(row), migrated.sessionResultsDao.getSessionResults("2026", "1", "qualy"))
            } finally {
                migrated.close()
                context.deleteDatabase(StintRoomDatabase.NAME)
            }
        }
    }

    private fun offMainThread(block: () -> Unit) {
        val executor = Executors.newSingleThreadExecutor()
        try {
            executor.submit(Callable { block() }).get()
        } finally {
            executor.shutdown()
        }
    }
}
