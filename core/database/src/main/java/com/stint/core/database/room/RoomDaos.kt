package com.stint.core.database.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

// Blocking DAOs on purpose: the repository layer already runs them on Dispatchers.IO
// (IoDispatchedF1Repository). Room refuses to run them on the main thread.

@Dao
internal abstract class DriverStandingsRoomDao {
    @Query("SELECT * FROM driver_standings ORDER BY position ASC")
    abstract fun getAll(): List<DriverStandingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertAll(items: List<DriverStandingEntity>)

    @Query("DELETE FROM driver_standings")
    abstract fun clear()

    @Transaction
    open fun replaceAll(items: List<DriverStandingEntity>) {
        clear()
        insertAll(items)
    }
}

@Dao
internal abstract class ConstructorStandingsRoomDao {
    @Query("SELECT * FROM constructor_standings ORDER BY position ASC")
    abstract fun getAll(): List<ConstructorStandingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertAll(items: List<ConstructorStandingEntity>)

    @Query("DELETE FROM constructor_standings")
    abstract fun clear()

    @Transaction
    open fun replaceAll(items: List<ConstructorStandingEntity>) {
        clear()
        insertAll(items)
    }
}

@Dao
internal abstract class GrandPrixRoomDao {
    @Query("SELECT * FROM grand_prix ORDER BY race_date ASC")
    abstract fun getAllGrandPrix(): List<GrandPrixEntity>

    @Query("SELECT * FROM grand_prix_session ORDER BY season, round, sort_order")
    abstract fun getAllSessions(): List<GrandPrixSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertGrandPrix(items: List<GrandPrixEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertSessions(items: List<GrandPrixSessionEntity>)

    /** Deleting the Grand Prix rows cascades to their sessions. */
    @Query("DELETE FROM grand_prix")
    abstract fun clear()

    @Transaction
    open fun replaceAll(grandPrix: List<GrandPrixEntity>, sessions: List<GrandPrixSessionEntity>) {
        clear()
        insertGrandPrix(grandPrix)
        insertSessions(sessions)
    }

    @Transaction
    open fun readAll(): Pair<List<GrandPrixEntity>, List<GrandPrixSessionEntity>> =
        getAllGrandPrix() to getAllSessions()
}

@Dao
internal abstract class LastRaceRoomDao {
    @Query("SELECT * FROM last_race_summary ORDER BY position ASC")
    abstract fun getAll(): List<LastRaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertAll(items: List<LastRaceEntity>)

    @Query("DELETE FROM last_race_summary")
    abstract fun clear()

    @Transaction
    open fun replaceAll(items: List<LastRaceEntity>) {
        clear()
        insertAll(items)
    }
}

@Dao
internal abstract class SessionResultsRoomDao {
    @Query(
        "SELECT * FROM session_results WHERE season = :season AND round = :round AND session_id = :sessionId " +
            "ORDER BY position ASC"
    )
    abstract fun get(season: String, round: String, sessionId: String): List<SessionResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertAll(items: List<SessionResultEntity>)

    @Query("DELETE FROM session_results WHERE season = :season AND round = :round AND session_id = :sessionId")
    abstract fun delete(season: String, round: String, sessionId: String)

    @Query("DELETE FROM session_results")
    abstract fun clearAll()

    @Query("DELETE FROM session_results WHERE season = :season")
    abstract fun clearSeason(season: String)

    @Query("DELETE FROM session_results WHERE season = :season AND round = :round")
    abstract fun clearRound(season: String, round: String)

    @Transaction
    open fun replace(season: String, round: String, sessionId: String, items: List<SessionResultEntity>) {
        delete(season, round, sessionId)
        insertAll(items)
    }
}

@Dao
internal abstract class RaceDocumentsRoomDao {
    @Query("SELECT json FROM race_documents WHERE season = :season AND round = :round AND kind = :kind")
    abstract fun get(season: String, round: Int, kind: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insert(document: RaceDocumentEntity)
}

@Dao
internal abstract class CacheMetadataRoomDao {
    @Query("SELECT * FROM cache_metadata WHERE cache_key = :key")
    abstract fun get(key: String): CacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun upsert(entity: CacheMetadataEntity)

    @Query("DELETE FROM cache_metadata WHERE cache_key = :key")
    abstract fun delete(key: String)

    @Query("DELETE FROM cache_metadata")
    abstract fun clear()
}
