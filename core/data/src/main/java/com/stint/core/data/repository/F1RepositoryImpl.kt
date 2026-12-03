package com.stint.core.data.repository

import com.stint.core.common.coroutines.suspendRunCatching
import kotlinx.coroutines.CancellationException
import com.stint.core.common.result.Result
import com.stint.core.common.result.asResult
import com.stint.core.common.time.TimeUtils
import com.stint.core.database.StintDatabase
import com.stint.core.database.policy.CachePolicy
import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CarTelemetry
import com.stint.core.model.CircuitOutline
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveSessionInfo
import com.stint.core.model.LapChart
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import com.stint.core.model.RaceWeekendSummary
import com.stint.core.model.RaceControlEvent
import com.stint.core.model.RaceLapData
import com.stint.core.model.RaceResult
import com.stint.core.model.SectorColor
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.SessionType
import com.stint.core.model.TeamRadioClip
import com.stint.core.model.TrackWeather
import com.stint.core.model.TyreCompound
import com.stint.core.network.api.JolpicaApi
import com.stint.core.network.api.OpenF1Api
import com.stint.core.network.client.ApiException
import com.stint.core.network.datasource.FirestorePastRacesDataSource
import com.stint.core.network.datasource.PastRacesDataSource
import com.stint.core.network.dto.JolpicaConstructorStandingsResponse
import com.stint.core.network.dto.JolpicaDriverStandingsResponse
import com.stint.core.network.dto.JolpicaQualifyingResponse
import com.stint.core.network.dto.JolpicaRaceResponse
import com.stint.core.network.dto.JolpicaResultsResponse
import com.stint.core.network.dto.JolpicaSprintResponse
import com.stint.core.network.dto.OpenF1CarDataDto
import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1IntervalDto
import com.stint.core.network.dto.OpenF1LapDto
import com.stint.core.network.dto.OpenF1PositionDto
import com.stint.core.network.dto.OpenF1RaceControlDto
import com.stint.core.network.dto.OpenF1SessionDto
import com.stint.core.network.dto.OpenF1StintDto
import com.stint.core.network.dto.OpenF1TeamRadioDto
import com.stint.core.network.dto.OpenF1WeatherDto
import com.stint.core.network.dto.RaceDto
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.Instant
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class F1RepositoryImpl internal constructor(
    private val jolpica: JolpicaApi,
    private val openF1: OpenF1Api,
    private val databaseProvider: () -> StintDatabase? = {
        if (StintDatabase.hasInstance()) StintDatabase.getInstance() else null
    },
    private val pastRacesDataSource: PastRacesDataSource = FirestorePastRacesDataSource(),
    private val now: () -> Instant = Instant::now,
    private val circuitOutlines: CircuitOutlineSource = CircuitOutlineSource { null }
) : F1Repository {

    private var cachedSeasonCalendar: List<GrandPrix>? = null
    private var cachedHeadshots: Map<String, String>? = null
    @Volatile
    private var cachedSeason: String? = null
    private var cachedPolePositions: Pair<Map<String, Int>, Map<String, Int>>? = null
    private val seasonWinnersCache = ConcurrentHashMap<String, Map<Int, PastRaceResult>>()
    private val classificationCache = ConcurrentHashMap<String, PastRace>()
    private val openF1SessionsByYear = ConcurrentHashMap<Int, List<OpenF1SessionDto>>()
    private val lapDataCache = ConcurrentHashMap<String, RaceLapData>()
    /** A race's laps take a dozen requests: never download them twice at the same time. */
    private val lapDataMutex = Mutex()

    private companion object {
        /** Shown when the API gave no value; never replaced by an invented one. */
        const val NO_VALUE = "—"

        /** Width of the car-data window requested for "the latest telemetry sample". */
        const val TELEMETRY_WINDOW_SECONDS = 10L
    }

    override fun getHomeDashboardStream(): Flow<Result<HomeDashboardData>> = flow {
        coroutineScope {
            val nextGpDeferred = async { getNextGrandPrix() }
            val driverLeaderDeferred = async { getDriverLeader() }
            val constructorLeaderDeferred = async { getConstructorLeader() }
            val lastRaceDeferred = async { getLastRaceSummary() }

            val nextGp = nextGpDeferred.await()
            val driverLeader = driverLeaderDeferred.await()
            val constructorLeader = constructorLeaderDeferred.await()
            val lastRacePair = lastRaceDeferred.await()

            val now = Instant.now()
            var activeOrNextSession: Session? = null
            var targetSessionTime: Instant? = null
            var isGpLive = false

            if (nextGp != null && nextGp.sessions.isNotEmpty()) {
                val sortedSessions = nextGp.sessions
                    .filter { it.startTime != null }
                    .sortedBy { it.startTime ?: Instant.MAX }

                val upcomingSession = sortedSessions.firstOrNull { session ->
                    val start = session.startTime ?: return@firstOrNull false
                    val end = start.plus(Duration.ofHours(2))
                    now.isBefore(end)
                }

                if (upcomingSession != null) {
                    val start = upcomingSession.startTime!!
                    val end = start.plus(Duration.ofHours(2))
                    if (now.isAfter(start) && now.isBefore(end)) {
                        isGpLive = true
                        activeOrNextSession = upcomingSession.copy(isLive = true)
                        targetSessionTime = end
                    } else {
                        activeOrNextSession = upcomingSession
                        targetSessionTime = start
                    }
                } else {
                    activeOrNextSession = sortedSessions.lastOrNull()
                    targetSessionTime = activeOrNextSession?.startTime
                }
            }

            val dashboardData = HomeDashboardData(
                nextGp = nextGp,
                activeOrNextSession = activeOrNextSession,
                targetSessionTime = targetSessionTime,
                isGpLive = isGpLive,
                driverLeader = driverLeader,
                constructorLeader = constructorLeader,
                lastRaceName = lastRacePair?.first,
                lastRaceWinner = lastRacePair?.second?.firstOrNull(),
                lastRacePodium = lastRacePair?.second?.take(3) ?: emptyList()
            )
            emit(dashboardData)
        }
    }.asResult()

    override suspend fun getNextGrandPrix(forceRefresh: Boolean): GrandPrix? {
        val mappedRaces = getSeasonCalendar(forceRefresh)
        if (mappedRaces.isEmpty()) return null
        val now = Instant.now()
        return mappedRaces.firstOrNull { gp ->
            val raceEndTime = (gp.raceInstant ?: Instant.MIN).plus(Duration.ofHours(3))
            now.isBefore(raceEndTime)
        } ?: mappedRaces.lastOrNull()
    }

    override suspend fun getSeasonCalendar(forceRefresh: Boolean): List<GrandPrix> {
        val db = databaseProvider()
        if (!forceRefresh) {
            val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_CALENDAR) ?: false
            if (isFresh) {
                val cached = db?.grandPrixDao?.getAll() ?: emptyList()
                if (cached.isNotEmpty()) {
                    cachedSeasonCalendar = cached
                    return cached
                }
            }
            cachedSeasonCalendar?.let { return it }
        }

        return try {
            val fresh = fetchSeasonCalendarFromNetwork()
            cachedSeasonCalendar = fresh
            db?.grandPrixDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CALENDAR, CachePolicy.TTL_CALENDAR_MS)
            fresh
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val fallback = db?.grandPrixDao?.getAll() ?: emptyList()
            if (fallback.isNotEmpty()) {
                cachedSeasonCalendar = fallback
                fallback
            } else {
                cachedSeasonCalendar ?: emptyList()
            }
        }
    }

    override fun getSeasonCalendarStream(): Flow<Result<List<GrandPrix>>> = flow {
        val db = databaseProvider()
        val cached = db?.grandPrixDao?.getAll() ?: cachedSeasonCalendar ?: emptyList()
        if (cached.isNotEmpty()) {
            emit(cached)
        }

        val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_CALENDAR) ?: false
        if (isFresh && cached.isNotEmpty()) {
            return@flow
        }

        try {
            val fresh = fetchSeasonCalendarFromNetwork()
            cachedSeasonCalendar = fresh
            db?.grandPrixDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CALENDAR, CachePolicy.TTL_CALENDAR_MS)
            emit(fresh)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (cached.isEmpty()) throw e
        }
    }.asResult()

    private suspend fun fetchSeasonCalendarFromNetwork(): List<GrandPrix> {
        val response: JolpicaRaceResponse = jolpica.calendar()
        val races = response.MRData.RaceTable.Races
        return races.map { mapToGrandPrix(it) }.sortedBy { it.round.toIntOrNull() ?: 0 }
    }

    override suspend fun getDriverLeader(): DriverStanding? {
        val db = databaseProvider()
        val cachedLeader = db?.driverStandingsDao?.getAll()?.firstOrNull()
        if (cachedLeader != null) return cachedLeader

        return try {
            val response: JolpicaDriverStandingsResponse = jolpica.driverStandings(1)
            val standingDto = response.MRData.StandingsTable.StandingsLists.firstOrNull()?.DriverStandings?.firstOrNull() ?: return null
            val constructor = standingDto.Constructors.firstOrNull()

            DriverStanding(
                position = standingDto.position.toIntOrNull() ?: 1,
                positionText = standingDto.positionText ?: standingDto.position,
                points = standingDto.points.toFloatOrNull() ?: 0f,
                wins = standingDto.wins.toIntOrNull() ?: 0,
                driverId = standingDto.Driver.driverId,
                permanentNumber = standingDto.Driver.permanentNumber ?: "",
                code = standingDto.Driver.code ?: standingDto.Driver.familyName.take(3).uppercase(),
                givenName = standingDto.Driver.givenName,
                familyName = standingDto.Driver.familyName,
                nationality = standingDto.Driver.nationality ?: "",
                constructorId = constructor?.constructorId ?: "",
                constructorName = constructor?.name ?: ""
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    override suspend fun getConstructorLeader(): ConstructorStanding? {
        val db = databaseProvider()
        val cachedLeader = db?.constructorStandingsDao?.getAll()?.firstOrNull()
        if (cachedLeader != null) return cachedLeader

        return try {
            val response: JolpicaConstructorStandingsResponse = jolpica.constructorStandings(1)
            val standingDto = response.MRData.StandingsTable.StandingsLists.firstOrNull()?.ConstructorStandings?.firstOrNull() ?: return null

            ConstructorStanding(
                position = standingDto.position.toIntOrNull() ?: 1,
                positionText = standingDto.positionText ?: standingDto.position,
                points = standingDto.points.toFloatOrNull() ?: 0f,
                wins = standingDto.wins.toIntOrNull() ?: 0,
                constructorId = standingDto.Constructor.constructorId,
                name = standingDto.Constructor.name,
                nationality = standingDto.Constructor.nationality ?: "",
                logoUrl = ConstructorLogos.getLogoUrl(standingDto.Constructor.constructorId)
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    override suspend fun getLastRaceSummary(forceRefresh: Boolean): Pair<String, List<RaceResult>>? {
        val db = databaseProvider()
        if (!forceRefresh) {
            val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_LAST_RACE) ?: false
            if (isFresh) {
                val cached = db?.lastRaceSummaryDao?.getLastRace()
                if (cached != null) return cached
            }
        }

        return try {
            val response: JolpicaResultsResponse = jolpica.lastRaceResults()
            val race = response.MRData.RaceTable.Races.firstOrNull()
            // The most recent finished race, whatever season it belongs to (also right at a season change).
            if (race != null && race.Results.isNotEmpty()) {
                val results = race.Results.map { item ->
                    RaceResult(
                        position = item.position.toIntOrNull() ?: 0,
                        positionText = item.positionText ?: item.position,
                        points = item.points?.toFloatOrNull() ?: 0f,
                        number = item.number ?: "",
                        driverId = item.Driver.driverId,
                        code = item.Driver.code ?: item.Driver.familyName.take(3).uppercase(),
                        givenName = item.Driver.givenName,
                        familyName = item.Driver.familyName,
                        nationality = item.Driver.nationality ?: "",
                        constructorId = item.Constructor?.constructorId ?: "",
                        constructorName = item.Constructor?.name ?: "",
                        status = item.status ?: "",
                        time = item.Time?.time,
                        fastestLapTime = item.FastestLap?.Time?.time
                    )
                }
                db?.lastRaceSummaryDao?.saveLastRace(race.raceName, results)
                db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_LAST_RACE, CachePolicy.TTL_LAST_RACE_MS)
                Pair(race.raceName, results)
            } else {
                fallbackToFirestoreLastRace(db)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            fallbackToFirestoreLastRace(db) ?: db?.lastRaceSummaryDao?.getLastRace()
        }
    }

    override suspend fun getCurrentSeason(): String {
        cachedSeason?.let { return it }
        // The calendar of the current season states its own season; fall back to the device year.
        val fromCalendar = suspendRunCatching { getSeasonCalendar() }.getOrNull()?.firstOrNull()?.season
        return (fromCalendar ?: java.time.Year.now(java.time.ZoneOffset.UTC).toString()).also {
            if (fromCalendar != null) cachedSeason = it
        }
    }

    override suspend fun getPastRaces(season: String?, forceRefresh: Boolean): List<PastRace> {
        return pastRacesDataSource.getPastRaces(season ?: getCurrentSeason(), forceRefresh = forceRefresh)
    }

    override suspend fun getPastRace(round: Int, season: String?, forceRefresh: Boolean): PastRace? {
        return pastRacesDataSource.getPastRaceByRound(round, season ?: getCurrentSeason(), forceRefresh = forceRefresh)
    }

    override suspend fun getCompletedWeekends(season: String?, forceRefresh: Boolean): List<RaceWeekendSummary> =
        if (season == null || season == getCurrentSeason()) {
            currentSeasonWeekends(forceRefresh)
        } else {
            pastSeasonWeekends(season, forceRefresh)
        }

    private suspend fun currentSeasonWeekends(forceRefresh: Boolean): List<RaceWeekendSummary> {
        // getSeasonCalendar hides failures behind an empty list: ask again so the real cause surfaces
        // instead of claiming that no race has been run.
        val calendar = getSeasonCalendar(forceRefresh).ifEmpty { fetchSeasonCalendarFromNetwork() }
        val season = calendar.firstOrNull()?.season ?: return emptyList()
        val db = databaseProvider()

        val winners = try {
            seasonWinners(season, forceRefresh)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (forceRefresh) throw e
            // Offline: the last list seen is better than the (manually seeded) Firestore backup.
            db?.raceDocumentsDao?.getSeason(season, final = false)?.let { return it }
            val backup = pastRacesDataSource.getPastRaces(season).toWinnersByRound().ifEmpty { throw e }
            return completedWeekends(calendar, backup)
        }
        return completedWeekends(calendar, winners)
            .also { persist { db?.raceDocumentsDao?.saveSeason(season, it, final = false) } }
    }

    /** A season that is over does not change: once complete it is served from Room. */
    private suspend fun pastSeasonWeekends(season: String, forceRefresh: Boolean): List<RaceWeekendSummary> {
        val db = databaseProvider()
        if (!forceRefresh) db?.raceDocumentsDao?.getSeason(season, final = true)?.let { return it }

        return try {
            val calendar = jolpica.seasonCalendar(season).MRData.RaceTable.Races
                .map { mapToGrandPrix(it) }
            val weekends = completedWeekends(calendar, seasonWinners(season, forceRefresh))
            if (weekends.all { it.winner != null }) {
                persist { db?.raceDocumentsDao?.saveSeason(season, weekends, final = true) }
            }
            weekends
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (forceRefresh) throw e
            // The snapshot taken while that season was the current one.
            db?.raceDocumentsDao?.getSeason(season, final = false) ?: throw e
        }
    }

    private fun completedWeekends(
        calendar: List<GrandPrix>,
        winners: Map<Int, PastRaceResult>
    ): List<RaceWeekendSummary> {
        val currentTime = now()
        return calendar
            .map { gp -> RaceWeekendSummary(gp, winners[gp.round.toIntOrNull()]) }
            .filter { it.winner != null || it.grandPrix.raceInstant?.isBefore(currentTime) == true }
            .sortedByDescending { it.round }
    }

    private suspend fun seasonWinners(season: String, forceRefresh: Boolean): Map<Int, PastRaceResult> {
        if (!forceRefresh) seasonWinnersCache[season]?.let { return it }
        return jolpica.seasonWinners(season).MRData.RaceTable.Races
            .map { it.toPastRace() }
            .toWinnersByRound()
            .also { if (it.isNotEmpty()) seasonWinnersCache[season] = it }
    }

    private fun List<PastRace>.toWinnersByRound(): Map<Int, PastRaceResult> =
        mapNotNull { race -> race.results.firstOrNull { it.position == 1 }?.let { race.round to it } }.toMap()

    override suspend fun getRaceClassification(round: Int, season: String?, forceRefresh: Boolean): PastRace? {
        val effectiveSeason = season ?: getCurrentSeason()
        val key = "$effectiveSeason/$round"
        if (!forceRefresh) classificationCache[key]?.let { return it }

        suspend fun backup(): PastRace? =
            pastRacesDataSource.getPastRaceByRound(round, effectiveSeason)?.takeIf { it.results.isNotEmpty() }

        // Network first: stewards can change a classification after the race. Room is the offline copy.
        val db = databaseProvider()
        return try {
            val race = jolpica.raceResults(effectiveSeason, round.toString()).MRData.RaceTable.Races
                .firstOrNull()
                ?.takeIf { it.Results.isNotEmpty() }
                ?.toPastRace()
            if (race != null) {
                classificationCache[key] = race
                persist { db?.raceDocumentsDao?.saveClassification(race) }
            }
            race ?: backup()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (forceRefresh) throw e
            db?.raceDocumentsDao?.getClassification(effectiveSeason, round) ?: backup() ?: throw e
        }
    }

    override suspend fun getCircuitOutline(circuitId: String): CircuitOutline? = circuitOutlines.load(circuitId)

    override suspend fun getLapChart(round: Int, season: String?, forceRefresh: Boolean): LapChart? {
        val effectiveSeason = season ?: getCurrentSeason()
        val race = getRaceClassification(round, effectiveSeason) ?: return null
        val laps = lapData(race, effectiveSeason, round, forceRefresh) ?: return null
        return buildLapChart(race, laps)
    }

    private suspend fun lapData(race: PastRace, season: String, round: Int, forceRefresh: Boolean): RaceLapData? =
        lapDataMutex.withLock {
            val key = "$season/$round"
            val db = databaseProvider()
            fun stored(): RaceLapData? = lapDataCache[key] ?: db?.raceDocumentsDao?.getLapData(season, round)

            if (!forceRefresh) stored()?.let { lapDataCache[key] = it; return@withLock it }
            try {
                val fetched = fetchLapData(season, round.toString())
                // Partial data (published while the race is being processed) is shown but not kept.
                if (fetched != null && fetched.isCompleteFor(race)) {
                    lapDataCache[key] = fetched
                    persist { db?.raceDocumentsDao?.saveLapData(season, round, fetched) }
                }
                fetched
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (forceRefresh) throw e
                stored() ?: throw e
            }
        }

    /** Every page of laps and pit stops; `null` when no lap has been published. */
    private suspend fun fetchLapData(season: String, round: String): RaceLapData? {
        val positions = mutableMapOf<String, MutableMap<Int, Int>>()
        var offset = 0
        do {
            val page = jolpica.laps(season, round, offset).MRData
            page.RaceTable.Races.firstOrNull()?.Laps.orEmpty().forEach { lap ->
                val number = lap.number.toIntOrNull() ?: return@forEach
                lap.Timings.forEach { timing ->
                    timing.position?.toIntOrNull()?.let { positions.getOrPut(timing.driverId) { mutableMapOf() }[number] = it }
                }
            }
            offset += JolpicaApi.PAGE_SIZE
        } while (offset < (page.total.toIntOrNull() ?: 0))
        if (positions.isEmpty()) return null

        val pitLaps = mutableMapOf<String, MutableList<Int>>()
        offset = 0
        do {
            val page = jolpica.pitStops(season, round, offset).MRData
            page.RaceTable.Races.firstOrNull()?.PitStops.orEmpty().forEach { stop ->
                stop.lap.toIntOrNull()?.let { pitLaps.getOrPut(stop.driverId) { mutableListOf() }.add(it) }
            }
            offset += JolpicaApi.PAGE_SIZE
        } while (offset < (page.total.toIntOrNull() ?: 0))

        return RaceLapData(
            // Consecutive laps from the first one: a hole would shift every later position.
            positions = positions.mapValues { (_, byLap) ->
                generateSequence(1) { it + 1 }.map { byLap[it] }.takeWhile { it != null }.filterNotNull().toList()
            },
            pitLaps = pitLaps
        )
    }

    /** Caching must never turn a successful answer into a failure. */
    private inline fun persist(write: () -> Unit) {
        try {
            write()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    private suspend fun fallbackToFirestoreLastRace(db: StintDatabase?): Pair<String, List<RaceResult>>? {
        return try {
            // Right after a season change the new season has no races yet: look at the previous one too.
            val current = getCurrentSeason()
            val pastRaces = listOfNotNull(current, current.toIntOrNull()?.minus(1)?.toString())
                .firstNotNullOfOrNull { s -> pastRacesDataSource.getPastRaces(s).takeIf { it.isNotEmpty() } }
                ?: emptyList()
            val latest = pastRaces.maxByOrNull { it.round }
            if (latest != null && latest.results.isNotEmpty()) {
                val mappedResults = latest.results.map { it.toRaceResult() }
                db?.lastRaceSummaryDao?.saveLastRace(latest.raceName, mappedResults)
                db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_LAST_RACE, CachePolicy.TTL_LAST_RACE_MS)
                Pair(latest.raceName, mappedResults)
            } else {
                db?.lastRaceSummaryDao?.getLastRace()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            db?.lastRaceSummaryDao?.getLastRace()
        }
    }

    override fun getDriverStandingsStream(): Flow<Result<List<DriverStanding>>> = flow {
        val db = databaseProvider()
        val cached = db?.driverStandingsDao?.getAll() ?: emptyList()
        if (cached.isNotEmpty()) {
            emit(cached)
        }

        val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_DRIVER_STANDINGS) ?: false
        if (isFresh && cached.isNotEmpty()) {
            return@flow
        }

        try {
            val fresh = fetchDriverStandingsFromNetwork()
            db?.driverStandingsDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_DRIVER_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            emit(fresh)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (cached.isEmpty()) throw e
        }
    }.asResult()

    override fun getConstructorStandingsStream(): Flow<Result<List<ConstructorStanding>>> = flow {
        val db = databaseProvider()
        val cached = db?.constructorStandingsDao?.getAll() ?: emptyList()
        if (cached.isNotEmpty()) {
            emit(cached)
        }

        val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_CONSTRUCTOR_STANDINGS) ?: false
        if (isFresh && cached.isNotEmpty()) {
            return@flow
        }

        try {
            val fresh = fetchConstructorStandingsFromNetwork()
            db?.constructorStandingsDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CONSTRUCTOR_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            emit(fresh)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (cached.isEmpty()) throw e
        }
    }.asResult()

    override suspend fun getDriverStandings(forceRefresh: Boolean): List<DriverStanding> {
        val db = databaseProvider()
        if (!forceRefresh) {
            val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_DRIVER_STANDINGS) ?: false
            if (isFresh) {
                val cached = db?.driverStandingsDao?.getAll() ?: emptyList()
                if (cached.isNotEmpty()) return cached
            }
        }

        return try {
            val fresh = fetchDriverStandingsFromNetwork()
            db?.driverStandingsDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_DRIVER_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            fresh
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val fallback = db?.driverStandingsDao?.getAll() ?: emptyList()
            if (fallback.isNotEmpty()) fallback else throw e
        }
    }

    private suspend fun fetchDriverStandingsFromNetwork(): List<DriverStanding> = coroutineScope {
        val standingsDeferred = async {
            jolpica.driverStandings(100)
        }
        val polesDeferred = async { fetchPolePositions() }
        val headshotsDeferred = async { fetchDriverHeadshots() }

        val standingsResponse = standingsDeferred.await()
        val (driverPoles, _) = polesDeferred.await()
        val headshotMap = headshotsDeferred.await()

        val standingsList = standingsResponse.MRData.StandingsTable.StandingsLists
            .firstOrNull()?.DriverStandings ?: emptyList()

        standingsList.map { dto ->
            val constructor = dto.Constructors.firstOrNull()
            val driverNumber = dto.Driver.permanentNumber ?: ""
            val code = dto.Driver.code ?: dto.Driver.familyName.take(3).uppercase()
            val familyName = dto.Driver.familyName
            val driverId = dto.Driver.driverId

            val rawHeadshot = (if (driverNumber.isNotBlank()) headshotMap[driverNumber] else null)
                ?: headshotMap[code.lowercase().trim()]
                ?: headshotMap[driverId.lowercase().trim()]
                ?: headshotMap[familyName.lowercase().trim()]

            val headshot = if (DriverHeadshots.isBrokenHeadshotUrl(rawHeadshot)) {
                DriverHeadshots.getHeadshotUrl(
                    driverId = driverId,
                    permanentNumber = driverNumber,
                    code = code,
                    familyName = familyName
                )
            } else {
                rawHeadshot
            }

            val poles = driverPoles[driverId] ?: 0

            DriverStanding(
                position = dto.position.toIntOrNull() ?: 1,
                positionText = dto.positionText ?: dto.position,
                points = dto.points.toFloatOrNull() ?: 0f,
                wins = dto.wins.toIntOrNull() ?: 0,
                driverId = driverId,
                permanentNumber = driverNumber,
                code = code,
                givenName = dto.Driver.givenName,
                familyName = familyName,
                nationality = dto.Driver.nationality ?: "",
                constructorId = constructor?.constructorId ?: "",
                constructorName = constructor?.name ?: "",
                poles = poles,
                headshotUrl = headshot
            )
        }
    }

    override suspend fun getConstructorStandings(forceRefresh: Boolean): List<ConstructorStanding> {
        val db = databaseProvider()
        if (!forceRefresh) {
            val isFresh = db?.cacheMetadataDao?.isCacheValid(CachePolicy.KEY_CONSTRUCTOR_STANDINGS) ?: false
            if (isFresh) {
                val cached = db?.constructorStandingsDao?.getAll() ?: emptyList()
                if (cached.isNotEmpty()) return cached
            }
        }

        return try {
            val fresh = fetchConstructorStandingsFromNetwork()
            db?.constructorStandingsDao?.insertAll(fresh)
            // An empty response must not mark the cache as fresh (old rows would be served as up-to-date).
            if (fresh.isNotEmpty()) db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CONSTRUCTOR_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            fresh
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val fallback = db?.constructorStandingsDao?.getAll() ?: emptyList()
            if (fallback.isNotEmpty()) fallback else throw e
        }
    }

    private suspend fun fetchConstructorStandingsFromNetwork(): List<ConstructorStanding> = coroutineScope {
        val standingsDeferred = async {
            jolpica.constructorStandings(100)
        }
        val polesDeferred = async { fetchPolePositions() }

        val standingsResponse = standingsDeferred.await()
        val (_, constructorPoles) = polesDeferred.await()

        val standingsList = standingsResponse.MRData.StandingsTable.StandingsLists
            .firstOrNull()?.ConstructorStandings ?: emptyList()

        standingsList.map { dto ->
            val constructorId = dto.Constructor.constructorId
            val poles = constructorPoles[constructorId] ?: 0

            ConstructorStanding(
                position = dto.position.toIntOrNull() ?: 1,
                positionText = dto.positionText ?: dto.position,
                points = dto.points.toFloatOrNull() ?: 0f,
                wins = dto.wins.toIntOrNull() ?: 0,
                constructorId = constructorId,
                name = dto.Constructor.name,
                nationality = dto.Constructor.nationality ?: "",
                poles = poles,
                logoUrl = ConstructorLogos.getLogoUrl(constructorId)
            )
        }
    }

    // Driver and constructor standings are loaded in parallel and both need the same data: one request,
    // not two (Jolpica allows 500 requests/hour). The lock makes the second caller wait for the cache.
    private val polesLock = Mutex()
    private val headshotsLock = Mutex()

    private suspend fun fetchPolePositions(forceRefresh: Boolean = false): Pair<Map<String, Int>, Map<String, Int>> =
        polesLock.withLock { loadPolePositions(forceRefresh) }

    private suspend fun fetchDriverHeadshots(forceRefresh: Boolean = false): Map<String, String> =
        headshotsLock.withLock { loadDriverHeadshots(forceRefresh) }

    private suspend fun loadPolePositions(forceRefresh: Boolean): Pair<Map<String, Int>, Map<String, Int>> {
        if (!forceRefresh) {
            cachedPolePositions?.let { return it }
        }
        return try {
            val response: JolpicaQualifyingResponse = jolpica.polePositions()
            val driverPoles = mutableMapOf<String, Int>()
            val constructorPoles = mutableMapOf<String, Int>()

            val races = response.MRData.RaceTable.Races
            for (race in races) {
                for (result in race.QualifyingResults) {
                    if (result.position == "1") {
                        val dId = result.Driver?.driverId
                        if (!dId.isNullOrEmpty()) {
                            driverPoles[dId] = (driverPoles[dId] ?: 0) + 1
                        }

                        val cId = result.Constructor?.constructorId
                        if (!cId.isNullOrEmpty()) {
                            constructorPoles[cId] = (constructorPoles[cId] ?: 0) + 1
                        }
                    }
                }
            }
            val resultPair = Pair(driverPoles, constructorPoles)
            cachedPolePositions = resultPair
            resultPair
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            cachedPolePositions ?: Pair(emptyMap(), emptyMap())
        }
    }

    private suspend fun loadDriverHeadshots(forceRefresh: Boolean): Map<String, String> {
        if (!forceRefresh) {
            cachedHeadshots?.let { return it }
        }
        return try {
            val drivers: List<OpenF1DriverDto> = openF1.latestDrivers()
            val map = mutableMapOf<String, String>()
            for (d in drivers) {
                val url = d.headshot_url
                if (!url.isNullOrBlank() && !DriverHeadshots.isBrokenHeadshotUrl(url)) {
                    d.driver_number?.let { map[it.toString()] = url }
                    d.name_acronym?.let { map[it.lowercase().trim()] = url }
                    d.last_name?.let { map[it.lowercase().trim()] = url }
                    d.full_name?.let { map[it.lowercase().trim()] = url }
                }
            }
            cachedHeadshots = map
            map
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            cachedHeadshots ?: emptyMap()
        }
    }

    private fun mapToGrandPrix(dto: RaceDto): GrandPrix {
        val raceInstant = TimeUtils.parseUtcInstant(dto.date, dto.time)
        val sessions = mutableListOf<Session>()

        dto.FirstPractice?.let {
            sessions.add(
                Session(
                    id = "fp1",
                    name = "Práctica Libre 1 (FP1)",
                    shortName = "FP1",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        dto.SecondPractice?.let {
            sessions.add(
                Session(
                    id = "fp2",
                    name = "Práctica Libre 2 (FP2)",
                    shortName = "FP2",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        dto.ThirdPractice?.let {
            sessions.add(
                Session(
                    id = "fp3",
                    name = "Práctica Libre 3 (FP3)",
                    shortName = "FP3",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        (dto.SprintQualifying ?: dto.SprintShootout)?.let {
            sessions.add(
                Session(
                    id = "sq",
                    name = "Clasificación Sprint",
                    shortName = "Sprint Shootout",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        dto.Sprint?.let {
            sessions.add(
                Session(
                    id = "sprint",
                    name = "Carrera Sprint",
                    shortName = "Sprint",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        dto.Qualifying?.let {
            sessions.add(
                Session(
                    id = "qualy",
                    name = "Clasificación",
                    shortName = "Qualy",
                    startTime = TimeUtils.parseUtcInstant(it.date, it.time)
                )
            )
        }

        sessions.add(
            Session(
                id = "race",
                name = "Gran Premio (Carrera)",
                shortName = "Carrera",
                startTime = raceInstant
            )
        )

        return GrandPrix(
            season = dto.season,
            round = dto.round,
            raceName = dto.raceName,
            circuitId = dto.Circuit?.circuitId ?: "",
            circuitName = dto.Circuit?.circuitName ?: "",
            locality = dto.Circuit?.Location?.locality ?: "",
            country = dto.Circuit?.Location?.country ?: "",
            raceDate = dto.date,
            raceTime = dto.time,
            raceInstant = raceInstant,
            sessions = sessions.sortedBy { it.startTime ?: Instant.MAX }
        )
    }

    override suspend fun getLatestSession(): LiveSessionInfo? {
        // Network errors propagate: callers decide how to present "could not load" (never a made-up session).
        val sessions: List<OpenF1SessionDto> = openF1.latestSessions()
        return sessions.firstOrNull()?.toDomain()
    }

    override suspend fun getSessions(countryName: String?, year: Int?): List<LiveSessionInfo> {
        return try {
            openF1.sessions(countryName, year).map { it.toDomain() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    override suspend fun getWeekendSessionKeys(grandPrix: GrandPrix): Map<String, Long> {
        val year = grandPrix.season.toIntOrNull() ?: return emptyMap()
        // One request lists every session of the year: reused by all the Grands Prix.
        val sessions = openF1SessionsByYear[year] ?: try {
            openF1.sessions(countryName = null, year = year)
                .also { if (it.isNotEmpty()) openF1SessionsByYear[year] = it }
        } catch (e: ApiException.NotFound) {
            emptyList()
        }
        return matchSessionKeys(grandPrix.sessions, sessions)
    }

    private fun OpenF1SessionDto.toDomain() = LiveSessionInfo(
        sessionKey = session_key,
        name = session_name,
        type = session_type,
        dateStart = date_start,
        dateEnd = date_end,
        isCancelled = is_cancelled
    )

    /**
     * Live data for [sessionKey] (or the latest session when `<= 0`).
     *
     * Throws when OpenF1 is unreachable, rate limited or has no data: the UI shows an error/empty
     * state. There is deliberately no fabricated fallback.
     */
    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData {
        val effectiveKey = if (sessionKey <= 0L) {
            getLatestSession()?.sessionKey
                ?: throw IllegalStateException("OpenF1 has no session available")
        } else sessionKey
        return fetchLiveSessionDataFromNetwork(effectiveKey)
    }

    override suspend fun getSessionResults(
        grandPrix: GrandPrix,
        session: Session,
        openF1SessionKey: Long?,
        forceRefresh: Boolean
    ): List<SessionResultRow> {
        val sId = session.id.lowercase()
        val sName = session.name.lowercase()
        val isSprintShootout = sId == "sq" || sId.contains("shootout") || (sId.contains("sprint") && sId.contains("qual")) || (sName.contains("sprint") && (sName.contains("clasific") || sName.contains("shootout") || sName.contains("qual")))
        val isQualifying = !isSprintShootout && (sId.contains("qual") || sName.contains("clasific"))
        val isSprint = !isSprintShootout && (sId.contains("sprint") || sName.contains("sprint"))
        val isRace = sId.contains("race") || sName.contains("carrera")
        val hasOpenF1Key = openF1SessionKey != null && openF1SessionKey > 0L

        val db = databaseProvider()
        if (!forceRefresh) {
            val cached = db?.sessionResultsDao?.getSessionResults(grandPrix.season, grandPrix.round, session.id)
            if (!cached.isNullOrEmpty()) return cached
        }

        // Official sources, in order of preference. An empty list means "no real data (yet)".
        val results: List<SessionResultRow> = try {
            when {
                isQualifying -> fetchQualifyingResultsFromJolpica(grandPrix.season, grandPrix.round)
                    .ifEmpty { if (hasOpenF1Key) fetchQualifyingResultsFromOpenF1(openF1SessionKey!!) else emptyList() }
                isSprintShootout -> if (hasOpenF1Key) fetchQualifyingResultsFromOpenF1(openF1SessionKey!!) else emptyList()
                isSprint -> fetchSprintResultsFromJolpica(grandPrix.season, grandPrix.round)
                    .ifEmpty { if (hasOpenF1Key) openF1ResultsOrEmpty(openF1SessionKey!!) else emptyList() }
                isRace -> fetchRaceResultsFromJolpica(grandPrix.season, grandPrix.round)
                    .ifEmpty {
                        pastRacesDataSource.getPastRaceByRound(
                            round = grandPrix.round.toIntOrNull() ?: 0,
                            season = grandPrix.season,
                            forceRefresh = forceRefresh
                        )?.results?.map { it.toSessionResultRow() } ?: emptyList()
                    }
                    .ifEmpty { if (hasOpenF1Key) openF1ResultsOrEmpty(openF1SessionKey!!) else emptyList() }
                else -> if (hasOpenF1Key) fetchPracticeResultsFromOpenF1(openF1SessionKey!!) else emptyList()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Network failure: serve what we previously stored, otherwise surface the error.
            val cachedFallback = db?.sessionResultsDao?.getSessionResults(grandPrix.season, grandPrix.round, session.id)
            if (!cachedFallback.isNullOrEmpty()) return cachedFallback
            // OpenF1 answers 404 for "no data": that is an empty classification, not a failure.
            if (e is ApiException.NotFound) return emptyList()
            throw e
        }

        // Only real, non-empty results are persisted.
        if (results.isNotEmpty()) {
            try {
                db?.sessionResultsDao?.saveSessionResults(grandPrix.season, grandPrix.round, session.id, results)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Ignore DB caching failure
            }
        }

        return results
    }

    /** Classification derived from OpenF1 live data, or empty when OpenF1 has nothing usable. */
    private suspend fun openF1ResultsOrEmpty(sessionKey: Long): List<SessionResultRow> =
        suspendRunCatching { getSessionResults(sessionKey) }.getOrDefault(emptyList())

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
        if (sessionKey <= 0L) return emptyList()

        val liveData = getLiveSessionData(sessionKey)
        val isTimed = liveData.sessionType == SessionType.PRACTICE || liveData.sessionType == SessionType.QUALIFYING
        return liveData.drivers.map { d ->
            // Only real values: when the API gave nothing for a driver, show a dash, not a made-up time.
            val timeOrGap = if (isTimed) {
                if (d.position == 1) d.bestLapTime ?: d.gapToLeader ?: NO_VALUE else d.gapToLeader ?: d.bestLapTime ?: NO_VALUE
            } else {
                if (d.position == 1) d.gapToLeader?.takeIf { it != "LEADER" } ?: d.lastLapTime ?: NO_VALUE else d.gapToLeader ?: NO_VALUE
            }
            SessionResultRow(
                position = d.position,
                driverNumber = d.driverNumber,
                code = d.code,
                driverName = d.fullName,
                constructorId = d.constructorId,
                constructorName = d.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = d.bestLapTime,
                laps = d.lapsCompleted,
                tyreCompound = d.tyreCompound
            )
        }
    }

    /** Latest car telemetry sample, or `null` when OpenF1 has none for this driver/session. */
    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
        val effectiveKey = if (sessionKey <= 0L) getLatestSession()?.sessionKey ?: return null else sessionKey
        // Only the most recent samples: the unfiltered endpoint returns the whole session (MBs).
        val window = telemetryWindow(effectiveKey)
        val carData: List<OpenF1CarDataDto> = openF1.carData(effectiveKey, driverNumber, window?.first, window?.second)
        val latest = carData.lastOrNull() ?: return null
        if (latest.speed == null && latest.rpm == null) return null
        return CarTelemetry(
            speed = latest.speed ?: 0,
            rpm = latest.rpm ?: 0,
            gear = latest.n_gear ?: 0,
            throttle = ((latest.throttle ?: 0).toFloat() / 100f).coerceIn(0f, 1f),
            brake = ((latest.brake ?: 0).toFloat() / 100f).coerceIn(0f, 1f),
            drs = (latest.drs ?: 0) in listOf(10, 12, 14)
        )
    }

    /**
     * The last [TELEMETRY_WINDOW_SECONDS] of the session as an ISO `since`/`until` pair: up to "now"
     * while it is live, up to its end once finished. `null` (= unbounded request) if the session
     * cannot be looked up: slower, but still correct.
     */
    private suspend fun telemetryWindow(sessionKey: Long): Pair<String, String?>? {
        val session = suspendRunCatching { openF1.session(sessionKey).firstOrNull() }.getOrNull() ?: return null
        val end = session.date_end?.let { TimeUtils.parseIsoInstant(it) }
        val now = Instant.now()
        return if (end == null || end.isAfter(now)) {
            now.minusSeconds(TELEMETRY_WINDOW_SECONDS).toString() to null
        } else {
            end.minusSeconds(TELEMETRY_WINDOW_SECONDS).toString() to end.toString()
        }
    }

    /** Real team radio clips only; empty when there are none or the API is unavailable. */
    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
        val effectiveKey = if (sessionKey <= 0L) {
            suspendRunCatching { getLatestSession()?.sessionKey }.getOrNull() ?: return emptyList()
        } else sessionKey
        val clips: List<OpenF1TeamRadioDto> = suspendRunCatching {
            openF1.teamRadio(effectiveKey, driverNumber)
        }.getOrDefault(emptyList())
        return clips.mapNotNull { dto ->
            val url = dto.recording_url?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            TeamRadioClip(
                driverNumber = dto.driver_number ?: driverNumber,
                audioUrl = url,
                date = dto.date ?: "",
                transcript = null
            )
        }
    }

    private suspend fun fetchLiveSessionDataFromNetwork(sessionKey: Long): LiveSessionData = coroutineScope {
        val driversDeferred = async {
            openF1.drivers(sessionKey)
        }
        val intervalsDeferred = async {
            suspendRunCatching {
                openF1.intervals(sessionKey)
            }.getOrDefault(emptyList())
        }
        val lapsDeferred = async {
            suspendRunCatching {
                openF1.laps(sessionKey)
            }.getOrDefault(emptyList())
        }
        val stintsDeferred = async {
            suspendRunCatching {
                openF1.stints(sessionKey)
            }.getOrDefault(emptyList())
        }
        val weatherDeferred = async {
            suspendRunCatching {
                openF1.weather(sessionKey)
            }.getOrDefault(emptyList())
        }
        val raceControlDeferred = async {
            suspendRunCatching {
                openF1.raceControl(sessionKey)
            }.getOrDefault(emptyList())
        }
        val sessionInfoDeferred = async {
            suspendRunCatching {
                openF1.session(sessionKey)
            }.getOrDefault(emptyList())
        }
        val positionsDeferred = async {
            suspendRunCatching {
                openF1.positions(sessionKey)
            }.getOrDefault(emptyList())
        }

        val rawDrivers = driversDeferred.await()
        if (rawDrivers.isEmpty()) {
            throw IllegalStateException("Empty drivers list for session $sessionKey")
        }

        val intervals = intervalsDeferred.await()
        val laps = lapsDeferred.await()
        val stints = stintsDeferred.await()
        val weatherList = weatherDeferred.await()
        val raceControlList = raceControlDeferred.await()
        val sessionList = sessionInfoDeferred.await()
        val positions = positionsDeferred.await()

        val latestPositionMap = positions.filter { it.driver_number != null && it.position != null }
            .groupBy { it.driver_number!! }
            .mapValues { (_, list) -> list.lastOrNull()?.position }

        val latestIntervalMap = intervals.filter { it.driver_number != null }
            .groupBy { it.driver_number!! }
            .mapValues { (_, list) -> list.lastOrNull() }

        val lapsByDriver = laps.filter { it.driver_number != null }
            .groupBy { it.driver_number!! }

        val latestStintMap = stints.filter { it.driver_number != null }
            .groupBy { it.driver_number!! }
            .mapValues { (_, list) -> list.lastOrNull() }

        val latestWeather = weatherList.lastOrNull()
        val weather = latestWeather?.let {
            TrackWeather(
                airTemp = it.air_temperature,
                trackTemp = it.track_temperature,
                humidity = it.humidity,
                rainfall = (it.rainfall ?: 0) > 0,
                windSpeed = it.wind_speed
            )
        }

        val sessionInfo = sessionList.firstOrNull()
        val rawSessionName = sessionInfo?.session_name ?: sessionInfo?.session_type ?: "Carrera"
        val rawSessionType = sessionInfo?.session_type ?: ""
        val sessionType = when {
            rawSessionName.contains("practice", ignoreCase = true) ||
                rawSessionName.contains("libre", ignoreCase = true) ||
                rawSessionName.contains("fp", ignoreCase = true) ||
                rawSessionType.contains("practice", ignoreCase = true) -> SessionType.PRACTICE
            rawSessionName.contains("qualifying", ignoreCase = true) ||
                rawSessionName.contains("clasific", ignoreCase = true) ||
                rawSessionName.contains("shootout", ignoreCase = true) ||
                rawSessionType.contains("qualifying", ignoreCase = true) -> SessionType.QUALIFYING
            rawSessionName.contains("sprint", ignoreCase = true) -> SessionType.SPRINT
            else -> SessionType.RACE
        }
        val isTimedSession = sessionType == SessionType.PRACTICE || sessionType == SessionType.QUALIFYING

        val hasChequered = raceControlList.any {
            it.flag.equals("CHEQUERED", ignoreCase = true) ||
                it.message?.contains("CHEQUERED", ignoreCase = true) == true
        }

        val raceStatus = when {
            hasChequered -> LiveTimingStatus.CHEQUERED
            raceControlList.any { it.message?.contains("SAFETY CAR", ignoreCase = true) == true && !it.message!!.contains("VIRTUAL", ignoreCase = true) && !it.message!!.contains("ENDING", ignoreCase = true) } -> LiveTimingStatus.SAFETY_CAR
            raceControlList.any { it.message?.contains("VIRTUAL SAFETY CAR", ignoreCase = true) == true && !it.message!!.contains("ENDING", ignoreCase = true) } -> LiveTimingStatus.VIRTUAL_SAFETY_CAR
            raceControlList.any { it.flag.equals("RED", ignoreCase = true) } -> LiveTimingStatus.RED
            raceControlList.any { it.flag.equals("YELLOW", ignoreCase = true) } -> LiveTimingStatus.YELLOW_SECTOR
            else -> LiveTimingStatus.GREEN
        }

        val raceControlEvents = raceControlList.takeLast(10).reversed().map {
            RaceControlEvent(
                category = it.category ?: "Message",
                flag = it.flag,
                message = it.message ?: "",
                scope = it.scope,
                sector = it.sector,
                time = it.date?.substringAfter("T")?.take(8)
            )
        }

        // Sector bests across the entire session
        val bestSessionS1 = laps.mapNotNull { it.duration_sector_1 }.filter { it > 0f }.minOrNull()
        val bestSessionS2 = laps.mapNotNull { it.duration_sector_2 }.filter { it > 0f }.minOrNull()
        val bestSessionS3 = laps.mapNotNull { it.duration_sector_3 }.filter { it > 0f }.minOrNull()

        // Best valid lap per driver
        val driverBestLaps = rawDrivers.associate { d ->
            val num = d.driver_number ?: -1
            val dLaps = lapsByDriver[num]?.filter { (it.lap_duration ?: 0f) > 0f && it.is_pit_out_lap != true } ?: emptyList()
            num to dLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
        }
        val overallBestLap = driverBestLaps.values.filterNotNull().minByOrNull { it.lap_duration ?: Float.MAX_VALUE }

        val sortedDrivers = if (sessionType == SessionType.PRACTICE) {
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val lapA = a.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                val lapB = b.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                lapA.compareTo(lapB)
            }
        } else if (latestPositionMap.isNotEmpty()) {
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val posA = a.driver_number?.let { latestPositionMap[it] } ?: 99
                val posB = b.driver_number?.let { latestPositionMap[it] } ?: 99
                posA.compareTo(posB)
            }
        } else if (isTimedSession) {
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val lapA = a.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                val lapB = b.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                lapA.compareTo(lapB)
            }
        } else {
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val gapA = a.driver_number?.let { latestIntervalMap[it]?.gap_to_leader } ?: Float.MAX_VALUE
                val gapB = b.driver_number?.let { latestIntervalMap[it]?.gap_to_leader } ?: Float.MAX_VALUE
                gapA.compareTo(gapB)
            }
        }

        val mappedDrivers = sortedDrivers.mapIndexed { index, d ->
            val num = d.driver_number ?: (index + 1)
            val code = d.name_acronym ?: d.last_name?.take(3)?.uppercase() ?: "DRV"
            val interval = latestIntervalMap[num]
            val driverLaps = lapsByDriver[num] ?: emptyList()
            val latestLap = driverLaps.lastOrNull()
            val bestLap = driverBestLaps[num]
            val stint = latestStintMap[num]
            val cId = resolveConstructorId(d.team_name)
            val driverPosition = if (sessionType == SessionType.PRACTICE) (index + 1) else (latestPositionMap[num] ?: (index + 1))

            val gapStr: String?
            val intervalStr: String?

            if (isTimedSession) {
                if (bestLap?.lap_duration != null) {
                    val lapDur = bestLap.lap_duration!!
                    if (driverPosition == 1 || index == 0) {
                        gapStr = formatLapDuration(lapDur)
                        intervalStr = "-"
                    } else {
                        val delta = overallBestLap?.lap_duration?.let { lapDur - it } ?: 0f
                        gapStr = String.format(Locale.US, "+%.3fs", delta)
                        val aheadDriver = sortedDrivers.getOrNull(index - 1)
                        val aheadLap = aheadDriver?.driver_number?.let { driverBestLaps[it]?.lap_duration }
                        // In qualifying the car ahead can hold a slower lap than this one (it set it in a later
                        // phase), so the raw difference may be negative: show "-" instead of "+-0.123s".
                        // Phase-aware gaps (via qualifying_phase) arrive with the API work in phase 5.
                        val intervalDelta = if (aheadLap != null) lapDur - aheadLap else null
                        intervalStr = if (intervalDelta != null && intervalDelta >= 0f) {
                            String.format(Locale.US, "+%.3fs", intervalDelta)
                        } else "-"
                    }
                } else {
                    gapStr = SessionResultRow.NO_TIME
                    intervalStr = "-"
                }
            } else {
                gapStr = when {
                    driverPosition == 1 || index == 0 -> "LEADER"
                    interval?.gap_to_leader != null -> String.format(Locale.US, "+%.3fs", interval.gap_to_leader)
                    else -> null
                }
                intervalStr = when {
                    driverPosition == 1 || index == 0 -> "-"
                    interval?.interval != null -> String.format(Locale.US, "+%.3fs", interval.interval)
                    else -> null
                }
            }

            val s1 = latestLap?.duration_sector_1 ?: bestLap?.duration_sector_1
            val s2 = latestLap?.duration_sector_2 ?: bestLap?.duration_sector_2
            val s3 = latestLap?.duration_sector_3 ?: bestLap?.duration_sector_3

            val s1Color = when {
                s1 == null -> SectorColor.INACTIVE
                bestSessionS1 != null && kotlin.math.abs(s1 - bestSessionS1) < 0.005f -> SectorColor.PURPLE
                else -> SectorColor.GREEN
            }
            val s2Color = when {
                s2 == null -> SectorColor.INACTIVE
                bestSessionS2 != null && kotlin.math.abs(s2 - bestSessionS2) < 0.005f -> SectorColor.PURPLE
                else -> SectorColor.GREEN
            }
            val s3Color = when {
                s3 == null -> SectorColor.INACTIVE
                bestSessionS3 != null && kotlin.math.abs(s3 - bestSessionS3) < 0.005f -> SectorColor.PURPLE
                else -> SectorColor.GREEN
            }

            DriverLiveTiming(
                position = driverPosition,
                positionDiff = 0,
                driverNumber = num,
                code = code,
                firstName = d.first_name ?: "",
                familyName = d.last_name ?: d.full_name ?: "",
                constructorId = cId,
                constructorName = d.team_name ?: "",
                gapToLeader = gapStr,
                intervalToAhead = intervalStr,
                lastLapTime = latestLap?.lap_duration?.let { formatLapDuration(it) },
                bestLapTime = bestLap?.lap_duration?.let { formatLapDuration(it) },
                s1Time = s1?.let { String.format(Locale.US, "%.3f", it) },
                s2Time = s2?.let { String.format(Locale.US, "%.3f", it) },
                s3Time = s3?.let { String.format(Locale.US, "%.3f", it) },
                s1Color = s1Color,
                s2Color = s2Color,
                s3Color = s3Color,
                tyreCompound = parseTyreCompound(stint?.compound),
                tyreLaps = stint?.tyre_age_at_start ?: 0,
                inPit = latestLap?.is_pit_out_lap == true,
                isOut = false,
                isDnf = false,
                currentLap = latestLap?.lap_number ?: driverLaps.size,
                lapsCompleted = driverLaps.size,
                telemetry = null
            )
        }

        val sessionTitle = sessionInfo?.session_name ?: rawSessionName
        val maxLap = mappedDrivers.maxOfOrNull { it.currentLap } ?: 1
        val isChequered = raceStatus == LiveTimingStatus.CHEQUERED
        val lapOrTimeString = when (sessionType) {
            SessionType.PRACTICE -> if (isChequered) "BANDERA A CUADROS - FINALIZADO" else "PRÁCTICA LIBRE EN VIVO"
            SessionType.QUALIFYING -> if (isChequered) "CLASIFICACIÓN FINALIZADA" else "CLASIFICACIÓN EN VIVO"
            // The total number of laps is not provided by OpenF1, so it is not shown.
            SessionType.SPRINT -> if (isChequered) "BANDERA A CUADROS" else "VUELTA $maxLap"
            SessionType.RACE -> if (isChequered) "BANDERA A CUADROS - FINALIZADA" else "VUELTA $maxLap"
        }

        LiveSessionData(
            sessionKey = sessionKey,
            sessionName = sessionTitle,
            raceStatus = raceStatus,
            lapOrTimeString = lapOrTimeString,
            weather = weather,
            drivers = mappedDrivers,
            carPositions = emptyMap(),
            raceControl = raceControlEvents,
            sessionType = sessionType,
            totalLaps = null,
            isSessionFinished = isChequered,
            currentLap = if (sessionType == SessionType.SPRINT || sessionType == SessionType.RACE) maxLap else null
        )
    }
    private suspend fun fetchQualifyingResultsFromJolpica(season: String, round: String): List<SessionResultRow> {
        return try {
            val response: JolpicaQualifyingResponse = jolpica.qualifying(season, round)
            val race = response.MRData.RaceTable.Races.firstOrNull() ?: return emptyList()
            val qualifyingResults = race.QualifyingResults
            if (qualifyingResults.isEmpty()) return emptyList()

            mapJolpicaQualifying(qualifyingResults)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun fetchRaceResultsFromJolpica(season: String, round: String): List<SessionResultRow> {
        return try {
            val response: JolpicaResultsResponse = jolpica.raceResults(season, round)
            val race = response.MRData.RaceTable.Races.firstOrNull() ?: return emptyList()
            val results = race.Results
            if (results.isEmpty()) return emptyList()

            results.mapIndexed { index, item ->
                val pos = item.position.toIntOrNull() ?: (index + 1)
                val num = item.number?.toIntOrNull() ?: item.Driver.permanentNumber?.toIntOrNull() ?: (index + 1)
                val code = item.Driver.code ?: item.Driver.familyName.take(3).uppercase()
                val name = "${item.Driver.givenName} ${item.Driver.familyName}".trim()
                val cId = item.Constructor?.constructorId.orEmpty()
                val cName = item.Constructor?.name.orEmpty()
                val laps = item.laps?.toIntOrNull() ?: 0

                // Local copies: smart casts on properties of DTOs declared in another module are impossible.
                val finishTime = item.Time?.time
                val finishStatus = item.status
                val displayTime = when {
                    index == 0 || pos == 1 -> finishTime ?: "FINALIZADO"
                    finishTime != null -> finishTime
                    !finishStatus.isNullOrBlank() -> finishStatus
                    else -> NO_VALUE
                }

                SessionResultRow(
                    position = pos,
                    driverNumber = num,
                    code = code,
                    driverName = name,
                    constructorId = cId,
                    constructorName = cName,
                    timeOrGap = displayTime,
                    bestLapTime = item.FastestLap?.Time?.time,
                    laps = laps,
                    tyreCompound = null,
                    points = item.points?.toFloatOrNull()
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun fetchSprintResultsFromJolpica(season: String, round: String): List<SessionResultRow> {
        return try {
            val response: JolpicaSprintResponse = jolpica.sprintResults(season, round)
            val sprintRace = response.MRData.RaceTable.Races.firstOrNull() ?: return emptyList()
            val results = sprintRace.SprintResults
            if (results.isEmpty()) return emptyList()

            results.mapIndexed { index, item ->
                val pos = item.position.toIntOrNull() ?: (index + 1)
                val num = item.number?.toIntOrNull() ?: item.Driver.permanentNumber?.toIntOrNull() ?: (index + 1)
                val code = item.Driver.code ?: item.Driver.familyName.take(3).uppercase()
                val name = "${item.Driver.givenName} ${item.Driver.familyName}".trim()
                val cId = item.Constructor?.constructorId.orEmpty()
                val cName = item.Constructor?.name.orEmpty()
                val laps = item.laps?.toIntOrNull() ?: 0

                // Local copies: smart casts on properties of DTOs declared in another module are impossible.
                val finishTime = item.Time?.time
                val finishStatus = item.status
                val displayTime = when {
                    index == 0 || pos == 1 -> finishTime ?: "FINALIZADO"
                    finishTime != null -> finishTime
                    !finishStatus.isNullOrBlank() -> finishStatus
                    else -> NO_VALUE
                }

                SessionResultRow(
                    position = pos,
                    driverNumber = num,
                    code = code,
                    driverName = name,
                    constructorId = cId,
                    constructorName = cName,
                    timeOrGap = displayTime,
                    bestLapTime = item.FastestLap?.Time?.time,
                    laps = laps,
                    tyreCompound = null,
                    points = item.points?.toFloatOrNull()
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    /**
     * Practice classification: the official one from `/session_result` (two small requests), or, when
     * OpenF1 has none, ranked by best lap from every lap of the session.
     */
    private suspend fun fetchPracticeResultsFromOpenF1(sessionKey: Long): List<SessionResultRow> {
        val official = try {
            openF1.sessionResult(sessionKey)
        } catch (e: ApiException.NotFound) {
            emptyList()
        }
        if (official.none { it.duration != null }) return practiceResultsFromLaps(sessionKey)

        val drivers = openF1.drivers(sessionKey)
        if (drivers.isEmpty()) return emptyList()
        return mapOpenF1PracticeResults(official, drivers, ::resolveConstructorId)
    }

    private suspend fun practiceResultsFromLaps(sessionKey: Long): List<SessionResultRow> {
        // Independent requests: ask for both at once (the API classes space them out if needed).
        val (laps: List<OpenF1LapDto>, rawDrivers: List<OpenF1DriverDto>) = coroutineScope {
            val lapsDeferred = async { openF1.laps(sessionKey) }
            val driversDeferred = async { openF1.drivers(sessionKey) }
            lapsDeferred.await() to driversDeferred.await()
        }
        if (rawDrivers.isEmpty()) return emptyList()

        val lapsByDriver = laps.filter { it.driver_number != null }.groupBy { it.driver_number!! }

        val driverBestLaps = rawDrivers.associate { d ->
            val num = d.driver_number ?: -1
            val dLaps = lapsByDriver[num]?.filter { (it.lap_duration ?: 0f) > 40f && it.is_pit_out_lap != true } ?: emptyList()
            num to dLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
        }

        val overallBestLap = driverBestLaps.values.filterNotNull().minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
        val overallBestSec = overallBestLap?.lap_duration

        val sortedDrivers = rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
            val lapA = a.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
            val lapB = b.driver_number?.let { driverBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
            lapA.compareTo(lapB)
        }

        return sortedDrivers.mapIndexed { index, d ->
            val num = d.driver_number ?: (index + 1)
            val code = d.name_acronym ?: d.last_name?.take(3)?.uppercase() ?: "DRV"
            val name = "${d.first_name.orEmpty()} ${d.last_name.orEmpty()}".trim()
            val cId = resolveConstructorId(d.team_name)
            val cName = d.team_name ?: ""
            val driverLaps = lapsByDriver[num] ?: emptyList()
            val bestLap = driverBestLaps[num]
            val lapDur = bestLap?.lap_duration

            val timeOrGap = when {
                lapDur == null -> SessionResultRow.NO_TIME
                index == 0 -> formatLapDuration(lapDur)
                overallBestSec != null && lapDur >= overallBestSec -> {
                    String.format(Locale.US, "+%.3fs", lapDur - overallBestSec)
                }
                else -> formatLapDuration(lapDur)
            }

            val lapsCount = driverLaps.mapNotNull { it.lap_number }.maxOrNull() ?: driverLaps.size

            SessionResultRow(
                position = index + 1,
                driverNumber = num,
                code = code,
                driverName = name,
                constructorId = cId,
                constructorName = cName,
                timeOrGap = timeOrGap,
                bestLapTime = lapDur?.let { formatLapDuration(it) },
                laps = lapsCount,
                tyreCompound = null
            )
        }
    }

    /**
     * Classification of a qualifying-type session from OpenF1 (Sprint Shootout, or when Jolpica has no
     * data): official final positions plus the best valid lap of each part, using the Q1/Q2/Q3 windows
     * announced by race control. Empty when OpenF1 has no drivers for the session.
     */
    private suspend fun fetchQualifyingResultsFromOpenF1(sessionKey: Long): List<SessionResultRow> = coroutineScope {
        val driversDeferred = async { suspendRunCatching { openF1.drivers(sessionKey) }.getOrDefault(emptyList()) }
        val positionsDeferred = async { suspendRunCatching { openF1.positions(sessionKey) }.getOrDefault(emptyList()) }
        val lapsDeferred = async { suspendRunCatching { openF1.laps(sessionKey) }.getOrDefault(emptyList()) }
        val raceControlDeferred = async { suspendRunCatching { openF1.raceControl(sessionKey) }.getOrDefault(emptyList()) }

        val drivers = driversDeferred.await()
        if (drivers.isEmpty()) return@coroutineScope emptyList()

        buildQualifyingRows(
            openF1QualifyingEntries(
                drivers = drivers,
                positions = positionsDeferred.await(),
                laps = lapsDeferred.await(),
                raceControl = raceControlDeferred.await(),
                constructorIdOf = ::resolveConstructorId
            )
        )
    }

    private fun resolveConstructorId(teamName: String?): String {
        val name = teamName?.lowercase()?.trim() ?: ""
        return when {
            name.contains("ferrari") -> "ferrari"
            name.contains("mercedes") -> "mercedes"
            name.contains("red bull") || name.contains("redbull") -> "red_bull"
            name.contains("mclaren") -> "mclaren"
            name.contains("aston") -> "aston_martin"
            name.contains("alpine") -> "alpine"
            name.contains("williams") -> "williams"
            name.contains("haas") -> "haas"
            name.contains("audi") -> "audi"
            name.contains("cadillac") -> "cadillac"
            name.contains("racing bulls") || name.contains("alphatauri") || name.contains("vcarb") || name.contains("cash app") || name == "rb" -> "rb"
            // The 2023-2025 name of the team that became Audi: earlier seasons keep their own colours.
            name.contains("sauber") || name.contains("kick") || name.contains("stake") ||
                name.contains("alfa romeo") -> "sauber"
            else -> name.replace(" ", "_")
        }
    }

    private fun parseTyreCompound(compoundStr: String?): TyreCompound {
        val c = compoundStr?.uppercase()?.trim() ?: return TyreCompound.UNKNOWN
        return when {
            c.contains("SOFT") -> TyreCompound.SOFT
            c.contains("MED") -> TyreCompound.MEDIUM
            c.contains("HARD") -> TyreCompound.HARD
            c.contains("INTER") -> TyreCompound.INTERMEDIATE
            c.contains("WET") -> TyreCompound.WET
            else -> TyreCompound.UNKNOWN
        }
    }

    private fun formatLapDuration(seconds: Float): String {
        val totalMillis = Math.round(seconds * 1000f)
        val totalSec = totalMillis / 1000
        val mins = totalSec / 60
        val secs = totalSec % 60
        val millis = totalMillis % 1000
        return String.format(Locale.US, "%d:%02d.%03d", mins, secs, millis)
    }
}

