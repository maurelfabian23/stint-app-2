package com.stint.core.network.repository

import com.stint.core.common.coroutines.suspendRunCatching
import kotlinx.coroutines.CancellationException
import com.stint.core.common.result.Result
import com.stint.core.common.result.asResult
import com.stint.core.common.time.TimeUtils
import com.stint.core.database.StintDatabase
import com.stint.core.database.policy.CachePolicy
import com.stint.core.model.CarPositionPoint
import com.stint.core.model.CarTelemetry
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverLiveTiming
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.LiveSessionData
import com.stint.core.model.LiveTimingStatus
import com.stint.core.model.PastRace
import com.stint.core.model.RaceControlEvent
import com.stint.core.model.RaceResult
import com.stint.core.model.SectorColor
import com.stint.core.model.Session
import com.stint.core.model.SessionResultRow
import com.stint.core.model.SessionType
import com.stint.core.model.TeamRadioClip
import com.stint.core.model.TrackWeather
import com.stint.core.model.TyreCompound
import com.stint.core.network.client.StintHttpClient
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
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.Instant
import java.util.Locale

class F1RepositoryImpl internal constructor(
    private val client: HttpClient,
    private val databaseProvider: () -> StintDatabase? = {
        if (StintDatabase.hasInstance()) StintDatabase.getInstance() else null
    },
    private val pastRacesDataSource: PastRacesDataSource = FirestorePastRacesDataSource()
) : F1Repository {

    constructor() : this(StintHttpClient.client)

    private var cachedSeasonCalendar: List<GrandPrix>? = null
    private var cachedHeadshots: Map<String, String>? = null
    private var cachedPolePositions: Pair<Map<String, Int>, Map<String, Int>>? = null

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
        val response: JolpicaRaceResponse = client.get("https://api.jolpi.ca/ergast/f1/current.json?limit=100").body()
        val races = response.MRData.RaceTable.Races
        return races.map { mapToGrandPrix(it) }.sortedBy { it.round.toIntOrNull() ?: 0 }
    }

    override suspend fun getDriverLeader(): DriverStanding? {
        val db = databaseProvider()
        val cachedLeader = db?.driverStandingsDao?.getAll()?.firstOrNull()
        if (cachedLeader != null) return cachedLeader

        return try {
            val response: JolpicaDriverStandingsResponse = client.get("https://api.jolpi.ca/ergast/f1/current/driverStandings.json?limit=1").body()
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
            val response: JolpicaConstructorStandingsResponse = client.get("https://api.jolpi.ca/ergast/f1/current/constructorStandings.json?limit=1").body()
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
            val response: JolpicaResultsResponse = client.get("https://api.jolpi.ca/ergast/f1/current/last/results.json").body()
            val race = response.MRData.RaceTable.Races.firstOrNull()
            if (race != null && race.season == "2026" && race.Results.isNotEmpty()) {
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

    override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> {
        return pastRacesDataSource.getPastRaces(season, forceRefresh = forceRefresh)
    }

    override suspend fun getPastRace(round: Int, season: String, forceRefresh: Boolean): PastRace? {
        return pastRacesDataSource.getPastRaceByRound(round, season, forceRefresh = forceRefresh)
    }

    private suspend fun fallbackToFirestoreLastRace(db: StintDatabase?): Pair<String, List<RaceResult>>? {
        return try {
            val pastRaces = pastRacesDataSource.getPastRaces("2026")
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
            client.get("https://api.jolpi.ca/ergast/f1/current/driverStandings.json?limit=100")
                .body<JolpicaDriverStandingsResponse>()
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
            client.get("https://api.jolpi.ca/ergast/f1/current/constructorStandings.json?limit=100")
                .body<JolpicaConstructorStandingsResponse>()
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

    private suspend fun fetchPolePositions(forceRefresh: Boolean = false): Pair<Map<String, Int>, Map<String, Int>> {
        if (!forceRefresh) {
            cachedPolePositions?.let { return it }
        }
        return try {
            val response: JolpicaQualifyingResponse = client.get("https://api.jolpi.ca/ergast/f1/current/qualifying/1.json?limit=100").body()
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

    private suspend fun fetchDriverHeadshots(forceRefresh: Boolean = false): Map<String, String> {
        if (!forceRefresh) {
            cachedHeadshots?.let { return it }
        }
        return try {
            val drivers: List<OpenF1DriverDto> = client.get("https://api.openf1.org/v1/drivers?session_key=latest").body()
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

        dto.SprintQualifying?.let {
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

    override suspend fun getLatestOpenF1Session(): OpenF1SessionDto? {
        return try {
            val sessions: List<OpenF1SessionDto> = client.get("https://api.openf1.org/v1/sessions?session_key=latest").body()
            sessions.firstOrNull() ?: getFallbackOpenF1Session()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            getFallbackOpenF1Session()
        }
    }

    override suspend fun getOpenF1Sessions(countryName: String?, year: Int?): List<OpenF1SessionDto> {
        return try {
            val url = buildString {
                append("https://api.openf1.org/v1/sessions")
                val params = mutableListOf<String>()
                if (!countryName.isNullOrBlank()) {
                    params.add("country_name=${countryName.replace(" ", "%20")}")
                }
                if (year != null) {
                    params.add("year=$year")
                }
                if (params.isNotEmpty()) {
                    append("?")
                    append(params.joinToString("&"))
                }
            }
            client.get(url).body()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    override suspend fun getOpenF1Positions(sessionKey: Long): List<OpenF1PositionDto> {
        return try {
            client.get("https://api.openf1.org/v1/position?session_key=$sessionKey").body()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData {
        val effectiveKey = if (sessionKey <= 0L) {
            try { getLatestOpenF1Session()?.session_key ?: 9642L } catch (e: Exception) { if (e is CancellationException) throw e; 9642L }
        } else sessionKey

        val sessionMeta = try {
            val sessions: List<OpenF1SessionDto> = client.get("https://api.openf1.org/v1/sessions?session_key=$effectiveKey").body()
            sessions.firstOrNull()
        } catch (e: Exception) { if (e is CancellationException) throw e; null }

        val isPracticeSession = sessionMeta?.session_name?.contains("practice", ignoreCase = true) == true ||
            sessionMeta?.session_name?.contains("libre", ignoreCase = true) == true ||
            sessionMeta?.session_type?.contains("practice", ignoreCase = true) == true

        return try {
            fetchLiveSessionDataFromNetwork(effectiveKey)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            createFallbackLiveSessionData(effectiveKey, isPractice = isPracticeSession)
        }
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
        val isPractice = !isSprintShootout && !isQualifying && !isSprint && !isRace

        val db = databaseProvider()
        if (!forceRefresh) {
            val cached = db?.sessionResultsDao?.getSessionResults(grandPrix.season, grandPrix.round, session.id)
            if (!cached.isNullOrEmpty()) {
                return cached
            }
        }

        var isFromNetwork = false
        val results: List<SessionResultRow> = try {
            when {
                isQualifying -> {
                    val qResults = fetchQualifyingResultsFromJolpica(grandPrix.season, grandPrix.round)
                    if (qResults.isNotEmpty()) {
                        isFromNetwork = true
                        qResults
                    } else if (openF1SessionKey != null && openF1SessionKey > 0L) {
                        val openF1 = fetchQualifyingResultsFromOpenF1(openF1SessionKey)
                        if (openF1.isNotEmpty()) {
                            isFromNetwork = true
                            openF1
                        } else {
                            generateDeterministicQualifyingResults(grandPrix, session)
                        }
                    } else {
                        generateDeterministicQualifyingResults(grandPrix, session)
                    }
                }
                isSprintShootout -> {
                    if (openF1SessionKey != null && openF1SessionKey > 0L) {
                        val openF1 = fetchQualifyingResultsFromOpenF1(openF1SessionKey)
                        if (openF1.isNotEmpty()) {
                            isFromNetwork = true
                            openF1
                        } else {
                            generateDeterministicQualifyingResults(grandPrix, session)
                        }
                    } else {
                        generateDeterministicQualifyingResults(grandPrix, session)
                    }
                }
                isSprint -> {
                    val sprintResults = fetchSprintResultsFromJolpica(grandPrix.season, grandPrix.round)
                    if (sprintResults.isNotEmpty()) {
                        isFromNetwork = true
                        sprintResults
                    } else if (openF1SessionKey != null && openF1SessionKey > 0L) {
                        val openF1 = getSessionResults(openF1SessionKey)
                        if (openF1.isNotEmpty()) {
                            isFromNetwork = true
                            openF1
                        } else {
                            generateDeterministicSprintResults(grandPrix, session)
                        }
                    } else {
                        generateDeterministicSprintResults(grandPrix, session)
                    }
                }
                isRace -> {
                    val raceResults = fetchRaceResultsFromJolpica(grandPrix.season, grandPrix.round)
                    if (raceResults.isNotEmpty()) {
                        isFromNetwork = true
                        raceResults
                    } else {
                        val pastRace = pastRacesDataSource.getPastRaceByRound(
                            round = grandPrix.round.toIntOrNull() ?: 0,
                            season = grandPrix.season,
                            forceRefresh = forceRefresh
                        )
                        if (pastRace != null && pastRace.results.isNotEmpty()) {
                            isFromNetwork = true
                            pastRace.results.map { it.toSessionResultRow() }
                        } else if (openF1SessionKey != null && openF1SessionKey > 0L) {
                            val openF1 = getSessionResults(openF1SessionKey)
                            if (openF1.isNotEmpty()) {
                                isFromNetwork = true
                                openF1
                            } else {
                                generateDeterministicRaceResults(grandPrix, session)
                            }
                        } else {
                            generateDeterministicRaceResults(grandPrix, session)
                        }
                    }
                }
                else -> {
                    if (openF1SessionKey != null && openF1SessionKey > 0L) {
                        try {
                            val openF1Results = fetchPracticeResultsFromOpenF1(openF1SessionKey)
                            if (openF1Results.isNotEmpty()) {
                                isFromNetwork = true
                                openF1Results
                            } else {
                                generateDeterministicPracticeResults(grandPrix, session)
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            generateDeterministicPracticeResults(grandPrix, session)
                        }
                    } else {
                        generateDeterministicPracticeResults(grandPrix, session)
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // If network failed during forceRefresh, check if we have previously cached SQLite data before using generated fallback
            val cachedFallback = db?.sessionResultsDao?.getSessionResults(grandPrix.season, grandPrix.round, session.id)
            if (!cachedFallback.isNullOrEmpty()) {
                return cachedFallback
            }
            when {
                isQualifying || isSprintShootout -> generateDeterministicQualifyingResults(grandPrix, session)
                isSprint -> generateDeterministicSprintResults(grandPrix, session)
                isRace -> generateDeterministicRaceResults(grandPrix, session)
                else -> generateDeterministicPracticeResults(grandPrix, session)
            }
        }

        // Only persist to SQLite database if we obtained real results from network
        if (isFromNetwork && results.isNotEmpty()) {
            try {
                db?.sessionResultsDao?.saveSessionResults(grandPrix.season, grandPrix.round, session.id, results)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Ignore DB caching failure
            }
        }

        return results
    }

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
        if (sessionKey <= 0L) {
            return generateFallbackSessionResults()
        }
        return try {
            val liveData = getLiveSessionData(sessionKey)
            if (liveData.drivers.isNotEmpty()) {
                val isTimed = liveData.sessionType == SessionType.PRACTICE || liveData.sessionType == SessionType.QUALIFYING
                liveData.drivers.map { d ->
                    val displayTime = if (isTimed) {
                        if (d.position == 1) {
                            d.bestLapTime ?: d.gapToLeader ?: "1:31.156"
                        } else if (d.gapToLeader == "SIN TIEMPO") {
                            "SIN TIEMPO"
                        } else {
                            d.gapToLeader ?: d.bestLapTime ?: "+0.250s"
                        }
                    } else {
                        if (d.position == 1) {
                            d.gapToLeader?.takeIf { it != "LEADER" } ?: d.lastLapTime ?: "1:28:15.221"
                        } else {
                            d.gapToLeader ?: "+0.000s"
                        }
                    }
                    SessionResultRow(
                        position = d.position,
                        driverNumber = d.driverNumber,
                        code = d.code,
                        driverName = d.fullName,
                        constructorId = d.constructorId,
                        constructorName = d.constructorName,
                        timeOrGap = displayTime,
                        bestLapTime = d.bestLapTime,
                        laps = d.lapsCompleted.coerceAtLeast(1),
                        tyreCompound = d.tyreCompound
                    )
                }
            } else {
                generateFallbackSessionResults()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            generateFallbackSessionResults()
        }
    }

    override suspend fun getDriverTelemetry(sessionKey: Long, driverNumber: Int): CarTelemetry? {
        val effectiveKey = if (sessionKey <= 0L) (getLatestOpenF1Session()?.session_key ?: 9642L) else sessionKey
        try {
            val carData: List<OpenF1CarDataDto> = client.get("https://api.openf1.org/v1/car_data?session_key=$effectiveKey&driver_number=$driverNumber").body()
            val latest = carData.lastOrNull()
            if (latest != null && (latest.speed != null || latest.rpm != null)) {
                return CarTelemetry(
                    speed = latest.speed ?: 0,
                    rpm = latest.rpm ?: 0,
                    gear = latest.n_gear ?: 0,
                    throttle = ((latest.throttle ?: 0).toFloat() / 100f).coerceIn(0f, 1f),
                    brake = ((latest.brake ?: 0).toFloat() / 100f).coerceIn(0f, 1f),
                    drs = (latest.drs ?: 0) in listOf(10, 12, 14)
                )
            }
        } catch (e: Exception) { if (e is CancellationException) throw e; }

        val seed = FALLBACK_2026_GRID.firstOrNull { it.number == driverNumber }
            ?: FALLBACK_2026_GRID.first()
        return CarTelemetry(
            speed = seed.speed,
            rpm = seed.rpm,
            gear = seed.gear,
            throttle = seed.throttle,
            brake = seed.brake,
            drs = seed.drs
        )
    }

    override suspend fun getDriverRadios(sessionKey: Long, driverNumber: Int): List<TeamRadioClip> {
        val effectiveKey = if (sessionKey <= 0L) (getLatestOpenF1Session()?.session_key ?: 9642L) else sessionKey
        return try {
            val clips: List<OpenF1TeamRadioDto> = client.get("https://api.openf1.org/v1/team_radio?session_key=$effectiveKey&driver_number=$driverNumber").body()
            if (clips.isNotEmpty()) {
                clips.map { dto ->
                    TeamRadioClip(
                        driverNumber = dto.driver_number ?: driverNumber,
                        audioUrl = dto.recording_url ?: "",
                        date = dto.date ?: "",
                        transcript = null
                    )
                }
            } else {
                generateFallbackRadios(driverNumber)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            generateFallbackRadios(driverNumber)
        }
    }

    private suspend fun fetchLiveSessionDataFromNetwork(sessionKey: Long): LiveSessionData = coroutineScope {
        val driversDeferred = async {
            client.get("https://api.openf1.org/v1/drivers?session_key=$sessionKey")
                .body<List<OpenF1DriverDto>>()
        }
        val intervalsDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/intervals?session_key=$sessionKey")
                    .body<List<OpenF1IntervalDto>>()
            }.getOrDefault(emptyList())
        }
        val lapsDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/laps?session_key=$sessionKey")
                    .body<List<OpenF1LapDto>>()
            }.getOrDefault(emptyList())
        }
        val stintsDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/stints?session_key=$sessionKey")
                    .body<List<OpenF1StintDto>>()
            }.getOrDefault(emptyList())
        }
        val weatherDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/weather?session_key=$sessionKey")
                    .body<List<OpenF1WeatherDto>>()
            }.getOrDefault(emptyList())
        }
        val raceControlDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/race_control?session_key=$sessionKey")
                    .body<List<OpenF1RaceControlDto>>()
            }.getOrDefault(emptyList())
        }
        val sessionInfoDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/sessions?session_key=$sessionKey")
                    .body<List<OpenF1SessionDto>>()
            }.getOrDefault(emptyList())
        }
        val positionsDeferred = async {
            suspendRunCatching {
                client.get("https://api.openf1.org/v1/position?session_key=$sessionKey")
                    .body<List<OpenF1PositionDto>>()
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
                    gapStr = "SIN TIEMPO"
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
        }.toMutableList()

        val existingNumbers = mappedDrivers.map { it.driverNumber }.toSet()
        val missingSeeds = FALLBACK_2026_GRID.filter { it.number !in existingNumbers }
        var nextPos = mappedDrivers.size + 1
        for (seed in missingSeeds) {
            val deltaSeed = String.format(Locale.US, "+%.3fs", 1.8f + (nextPos * 0.12f))
            mappedDrivers.add(
                DriverLiveTiming(
                    position = nextPos++,
                    positionDiff = seed.positionDiff,
                    driverNumber = seed.number,
                    code = seed.code,
                    firstName = seed.firstName,
                    familyName = seed.familyName,
                    constructorId = seed.constructorId,
                    constructorName = seed.constructorName,
                    gapToLeader = if (isTimedSession) deltaSeed else seed.gapToLeader,
                    intervalToAhead = if (isTimedSession) "+0.120s" else seed.intervalToAhead,
                    lastLapTime = seed.lastLap,
                    bestLapTime = seed.bestLap,
                    s1Time = seed.s1,
                    s2Time = seed.s2,
                    s3Time = seed.s3,
                    s1Color = seed.s1Color,
                    s2Color = seed.s2Color,
                    s3Color = seed.s3Color,
                    tyreCompound = seed.tyreCompound,
                    tyreLaps = seed.tyreLaps,
                    inPit = seed.inPit,
                    isOut = seed.isOut,
                    isDnf = seed.isDnf,
                    currentLap = seed.currentLap,
                    lapsCompleted = seed.currentLap,
                    telemetry = CarTelemetry(
                        speed = seed.speed,
                        rpm = seed.rpm,
                        gear = seed.gear,
                        throttle = seed.throttle,
                        brake = seed.brake,
                        drs = seed.drs
                    )
                )
            )
        }

        val sessionTitle = sessionInfo?.session_name ?: if (isTimedSession) "Práctica Libre 1" else "Gran Premio (Carrera)"
        val maxLap = mappedDrivers.maxOfOrNull { it.currentLap } ?: 1
        val isChequered = raceStatus == LiveTimingStatus.CHEQUERED
        val lapOrTimeString = when (sessionType) {
            SessionType.PRACTICE -> if (isChequered) "BANDERA A CUADROS - FINALIZADO" else "PRÁCTICA LIBRE EN VIVO"
            SessionType.QUALIFYING -> if (isChequered) "CLASIFICACIÓN FINALIZADA" else "CLASIFICACIÓN EN VIVO"
            SessionType.SPRINT -> if (isChequered) "BANDERA A CUADROS" else "VUELTA $maxLap / 19"
            SessionType.RACE -> if (isChequered) "BANDERA A CUADROS - FINALIZADA" else "VUELTA $maxLap / 57"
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
            totalLaps = if (isTimedSession) null else 57,
            isSessionFinished = isChequered
        )
    }

    private fun createFallbackLiveSessionData(
        sessionKey: Long,
        isPractice: Boolean = false
    ): LiveSessionData {
        val sType = if (isPractice) SessionType.PRACTICE else SessionType.RACE
        return LiveSessionData(
            sessionKey = sessionKey,
            sessionName = if (isPractice) "Práctica Libre 1 (Singapur)" else "Gran Premio de Singapur (Carrera)",
            raceStatus = LiveTimingStatus.CHEQUERED,
            lapOrTimeString = if (isPractice) "SESIÓN FINALIZADA" else "VUELTA 62 / 62",
            weather = TrackWeather(
                airTemp = 31.9f,
                trackTemp = 47.5f,
                humidity = 65.0f,
                rainfall = false,
                windSpeed = 1.9f
            ),
            drivers = generateFallbackDrivers(isPractice),
            carPositions = emptyMap(),
            raceControl = generateFallbackRaceControlEvents(isPractice),
            sessionType = sType,
            totalLaps = if (isPractice) null else 62,
            isSessionFinished = true
        )
    }

    private fun generateFallbackDrivers(isPractice: Boolean = false): List<DriverLiveTiming> {
        return FALLBACK_2026_GRID.mapIndexed { index, seed ->
            val practiceGap = if (index == 0) seed.bestLap else String.format(Locale.US, "+%.3fs", index * 0.145f + 0.080f)
            val practiceInt = if (index == 0) "-" else String.format(Locale.US, "+%.3fs", 0.120f + (index % 3) * 0.025f)
            val lapsCount = 18 + (index * 3) % 9

            DriverLiveTiming(
                position = seed.position,
                positionDiff = seed.positionDiff,
                driverNumber = seed.number,
                code = seed.code,
                firstName = seed.firstName,
                familyName = seed.familyName,
                constructorId = seed.constructorId,
                constructorName = seed.constructorName,
                gapToLeader = if (isPractice) practiceGap else seed.gapToLeader,
                intervalToAhead = if (isPractice) practiceInt else seed.intervalToAhead,
                lastLapTime = seed.lastLap,
                bestLapTime = seed.bestLap,
                s1Time = seed.s1,
                s2Time = seed.s2,
                s3Time = seed.s3,
                s1Color = seed.s1Color,
                s2Color = seed.s2Color,
                s3Color = seed.s3Color,
                tyreCompound = seed.tyreCompound,
                tyreLaps = seed.tyreLaps,
                inPit = seed.inPit,
                isOut = seed.isOut,
                isDnf = seed.isDnf,
                currentLap = if (isPractice) lapsCount else seed.currentLap,
                lapsCompleted = if (isPractice) lapsCount else seed.currentLap,
                telemetry = CarTelemetry(
                    speed = seed.speed,
                    rpm = seed.rpm,
                    gear = seed.gear,
                    throttle = seed.throttle,
                    brake = seed.brake,
                    drs = seed.drs
                )
            )
        }
    }

    private fun generateFallbackRaceControlEvents(isPractice: Boolean = false): List<RaceControlEvent> {
        return listOf(
            RaceControlEvent(
                category = "Flag",
                flag = "CHEQUERED",
                message = if (isPractice) "BANDERA A CUADROS - PRÁCTICA LIBRE 1 FINALIZADA" else "BANDERA A CUADROS - CARRERA FINALIZADA",
                scope = "Track",
                sector = null,
                time = "15:00:00"
            ),
            RaceControlEvent(
                category = "TrackLimits",
                flag = "BLACK_WHITE",
                message = "CONTROL DE CARRERA: CAR 44 (HAM) TIME 2:05.344 DELETED - TRACK LIMITS",
                scope = "Driver",
                sector = 2,
                time = "14:48:12"
            ),
            RaceControlEvent(
                category = "Flag",
                flag = "GREEN",
                message = "PISTA LIBRE - BANDERA VERDE EN TODOS LOS SECTORES",
                scope = "Track",
                sector = null,
                time = "14:15:00"
            ),
            RaceControlEvent(
                category = "Drs",
                flag = null,
                message = "DRS ACTIVADO",
                scope = "Track",
                sector = null,
                time = "14:04:15"
            )
        )
    }

    private fun generateFallbackSessionResults(): List<SessionResultRow> {
        val baseLapSec = 91.156f
        val totalLaps = 57
        val p1TotalSec = totalLaps * (baseLapSec + 4.2f) + 22f
        val p1Formatted = formatRaceDuration(p1TotalSec)

        return FALLBACK_2026_GRID.mapIndexed { index, seed ->
            val pos = seed.position
            val isP1 = pos == 1
            val isDnf = pos >= 21
            val gap = when {
                isP1 -> p1Formatted
                isDnf -> "DNF"
                pos >= 17 -> "+1 Lap"
                else -> String.format(Locale.US, "+%.3fs", index * 2.85f + 1.25f)
            }
            SessionResultRow(
                position = pos,
                driverNumber = seed.number,
                code = seed.code,
                driverName = "${seed.firstName} ${seed.familyName}",
                constructorId = seed.constructorId,
                constructorName = seed.constructorName,
                timeOrGap = gap,
                bestLapTime = seed.bestLap,
                laps = if (isDnf) 45 else if (pos >= 17) 56 else 57,
                tyreCompound = seed.tyreCompound
            )
        }
    }

    private suspend fun fetchQualifyingResultsFromJolpica(season: String, round: String): List<SessionResultRow> {
        return try {
            val response: JolpicaQualifyingResponse = client.get("https://api.jolpi.ca/ergast/f1/$season/$round/qualifying.json?limit=50").body()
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
            val response: JolpicaResultsResponse = client.get("https://api.jolpi.ca/ergast/f1/$season/$round/results.json?limit=50").body()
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

                val displayTime = when {
                    index == 0 || pos == 1 -> item.Time?.time ?: "FINALIZADO"
                    item.Time?.time != null -> item.Time.time
                    !item.status.isNullOrBlank() -> item.status
                    else -> "+0.000s"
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
                    tyreCompound = TyreCompound.HARD
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun fetchSprintResultsFromJolpica(season: String, round: String): List<SessionResultRow> {
        return try {
            val response: JolpicaSprintResponse = client.get("https://api.jolpi.ca/ergast/f1/$season/$round/sprint.json?limit=50").body()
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

                val displayTime = when {
                    index == 0 || pos == 1 -> item.Time?.time ?: "FINALIZADO"
                    item.Time?.time != null -> item.Time.time
                    !item.status.isNullOrBlank() -> item.status
                    else -> "+0.000s"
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
                    tyreCompound = TyreCompound.MEDIUM
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    private suspend fun fetchPracticeResultsFromOpenF1(sessionKey: Long): List<SessionResultRow> {
        val laps: List<OpenF1LapDto> = client.get("https://api.openf1.org/v1/laps?session_key=$sessionKey").body()
        val rawDrivers: List<OpenF1DriverDto> = client.get("https://api.openf1.org/v1/drivers?session_key=$sessionKey").body()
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
                lapDur == null -> "SIN TIEMPO"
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
                tyreCompound = TyreCompound.SOFT
            )
        }
    }

    private suspend fun fetchQualifyingResultsFromOpenF1(sessionKey: Long): List<SessionResultRow> {
        val rawDrivers: List<OpenF1DriverDto> = try {
            client.get("https://api.openf1.org/v1/drivers?session_key=$sessionKey").body()
        } catch (_: Exception) {
            emptyList()
        }
        if (rawDrivers.isEmpty()) return emptyList()

        val positions: List<OpenF1PositionDto> = try {
            client.get("https://api.openf1.org/v1/position?session_key=$sessionKey").body()
        } catch (_: Exception) {
            emptyList()
        }

        val laps: List<OpenF1LapDto> = try {
            client.get("https://api.openf1.org/v1/laps?session_key=$sessionKey").body()
        } catch (_: Exception) {
            emptyList()
        }

        val latestPositionMap = positions
            .filter { it.driver_number != null && it.position != null }
            .groupBy { it.driver_number!! }
            .mapValues { (_, list) -> list.last().position!! }

        val lapsByDriver = laps
            .filter { it.driver_number != null }
            .groupBy { it.driver_number!! }

        val q1EliminatedCutoffPos = if (rawDrivers.size >= 22) 17 else 16
        val q2EliminatedCutoffPos = 11

        val q1EliminatedDates = positions
            .filter { it.driver_number != null && (latestPositionMap[it.driver_number!!] ?: 99) >= q1EliminatedCutoffPos }
            .mapNotNull { it.date }
        val q1CutoffDate = q1EliminatedDates.maxOrNull()

        val q2EliminatedDates = positions
            .filter {
                val pos = latestPositionMap[it.driver_number] ?: 99
                pos in q2EliminatedCutoffPos until q1EliminatedCutoffPos
            }
            .mapNotNull { it.date }
        val q2CutoffDate = q2EliminatedDates.maxOrNull()

        val sortedDrivers = if (latestPositionMap.isNotEmpty()) {
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val posA = a.driver_number?.let { latestPositionMap[it] } ?: 99
                val posB = b.driver_number?.let { latestPositionMap[it] } ?: 99
                posA.compareTo(posB)
            }
        } else {
            val driverAllBestLaps = rawDrivers.associate { d ->
                val num = d.driver_number ?: -1
                val dLaps = lapsByDriver[num]?.filter { (it.lap_duration ?: 0f) > 40f && it.is_pit_out_lap != true } ?: emptyList()
                num to dLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
            }
            rawDrivers.distinctBy { it.driver_number }.sortedWith { a, b ->
                val lapA = a.driver_number?.let { driverAllBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                val lapB = b.driver_number?.let { driverAllBestLaps[it]?.lap_duration } ?: Float.MAX_VALUE
                lapA.compareTo(lapB)
            }
        }

        val officialLapsByDriver = rawDrivers.associate { d ->
            val num = d.driver_number ?: -1
            val pos = latestPositionMap[num] ?: 99
            val cleanLaps = lapsByDriver[num]?.filter { (it.lap_duration ?: 0f) > 40f && it.is_pit_out_lap != true && !it.date_start.isNullOrBlank() } ?: emptyList()

            val lap = when {
                pos < q2EliminatedCutoffPos -> {
                    val q3Laps = if (q2CutoffDate != null) {
                        cleanLaps.filter { (it.date_start ?: "") > q2CutoffDate }
                    } else emptyList()
                    q3Laps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                        ?: cleanLaps.filter { q1CutoffDate == null || (it.date_start ?: "") > q1CutoffDate }.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                        ?: cleanLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                }
                pos < q1EliminatedCutoffPos -> {
                    val q2Laps = cleanLaps.filter {
                        (q1CutoffDate == null || (it.date_start ?: "") > q1CutoffDate) &&
                            (q2CutoffDate == null || (it.date_start ?: "") <= q2CutoffDate)
                    }
                    q2Laps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                        ?: cleanLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                }
                else -> {
                    val q1Laps = cleanLaps.filter { q1CutoffDate == null || (it.date_start ?: "") <= q1CutoffDate }
                    q1Laps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                        ?: cleanLaps.minByOrNull { it.lap_duration ?: Float.MAX_VALUE }
                }
            }
            num to lap
        }

        val p1Driver = sortedDrivers.firstOrNull()
        val p1LapDur = p1Driver?.driver_number?.let { officialLapsByDriver[it]?.lap_duration }

        return sortedDrivers.mapIndexed { index, d ->
            val num = d.driver_number ?: (index + 1)
            val pos = latestPositionMap[num] ?: (index + 1)
            val code = d.name_acronym ?: d.last_name?.take(3)?.uppercase() ?: "DRV"
            val name = "${d.first_name.orEmpty()} ${d.last_name.orEmpty()}".trim()
            val cId = resolveConstructorId(d.team_name)
            val cName = d.team_name ?: ""
            val driverLaps = lapsByDriver[num] ?: emptyList()
            val qualLap = officialLapsByDriver[num]
            val lapDur = qualLap?.lap_duration

            val timeOrGap = when {
                lapDur == null -> "SIN TIEMPO"
                index == 0 || pos == 1 -> formatLapDuration(lapDur)
                p1LapDur != null && lapDur >= p1LapDur -> {
                    String.format(Locale.US, "+%.3fs", lapDur - p1LapDur)
                }
                else -> formatLapDuration(lapDur)
            }

            val lapsCount = driverLaps.mapNotNull { it.lap_number }.maxOrNull() ?: driverLaps.size

            SessionResultRow(
                position = pos,
                driverNumber = num,
                code = code,
                driverName = name,
                constructorId = cId,
                constructorName = cName,
                timeOrGap = timeOrGap,
                bestLapTime = lapDur?.let { formatLapDuration(it) },
                laps = lapsCount,
                tyreCompound = TyreCompound.SOFT
            )
        }
    }

    private fun generateDeterministicPracticeResults(
        grandPrix: GrandPrix,
        session: Session
    ): List<SessionResultRow> {
        val seed = "${grandPrix.season}_${grandPrix.round}_${session.id}".hashCode().toLong()
        val random = java.util.Random(seed)
        val baseSec = getCircuitBaseLapTimeSeconds(grandPrix.circuitId)

        val scoredDrivers = FALLBACK_2026_GRID.mapIndexed { idx, d ->
            val jitter = (random.nextInt(300) - 150) / 1000f
            val rankScore = (idx * 0.12f) + jitter
            Pair(rankScore, d)
        }.sortedBy { it.first }

        val p1BaseLap = baseSec + ((random.nextInt(400)) / 1000f)
        var accumulatedDelta = 0f

        return scoredDrivers.mapIndexed { index, (_, d) ->
            val pos = index + 1
            if (index > 0) {
                val step = 0.035f + ((random.nextInt(120)) / 1000f)
                accumulatedDelta += step
            }
            val bestLapSec = p1BaseLap + accumulatedDelta
            val bestLapFormatted = formatLapDuration(bestLapSec)

            val timeOrGap = if (pos == 1) {
                bestLapFormatted
            } else {
                String.format(Locale.US, "+%.3fs", accumulatedDelta)
            }

            val lapsCount = 18 + (Math.abs(random.nextInt()) % 7) // 18 to 24 laps

            val compound = when ((pos + (session.id.hashCode() % 3)) % 3) {
                0 -> TyreCompound.SOFT
                1 -> TyreCompound.MEDIUM
                else -> TyreCompound.HARD
            }

            SessionResultRow(
                position = pos,
                driverNumber = d.number,
                code = d.code,
                driverName = "${d.firstName} ${d.familyName}",
                constructorId = d.constructorId,
                constructorName = d.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = bestLapFormatted,
                laps = lapsCount,
                tyreCompound = compound
            )
        }
    }

    private fun generateDeterministicQualifyingResults(
        grandPrix: GrandPrix,
        session: Session
    ): List<SessionResultRow> {
        val seed = "${grandPrix.season}_${grandPrix.round}_${session.id}".hashCode().toLong()
        val random = java.util.Random(seed)
        val baseSec = getCircuitBaseLapTimeSeconds(grandPrix.circuitId)

        val scoredDrivers = FALLBACK_2026_GRID.mapIndexed { idx, d ->
            val jitter = (random.nextInt(260) - 130) / 1000f
            val rankScore = (idx * 0.10f) + jitter
            Pair(rankScore, d)
        }.sortedBy { it.first }

        val poleLapSec = baseSec + ((random.nextInt(300)) / 1000f)
        var accumulatedDelta = 0f

        return scoredDrivers.mapIndexed { index, (_, d) ->
            val pos = index + 1
            if (index > 0) {
                val step = 0.025f + ((random.nextInt(90)) / 1000f)
                accumulatedDelta += step
            }
            val bestLapSec = poleLapSec + accumulatedDelta
            val bestLapFormatted = formatLapDuration(bestLapSec)

            val timeOrGap = if (pos == 1) {
                bestLapFormatted
            } else {
                String.format(Locale.US, "+%.3fs", accumulatedDelta)
            }

            val lapsCount = when {
                pos <= 10 -> 18 + (Math.abs(random.nextInt()) % 3) // Q3: 18-20 laps
                pos <= 16 -> 12 + (Math.abs(random.nextInt()) % 3) // Q2: 12-14 laps
                else -> 6 + (Math.abs(random.nextInt()) % 3)       // Q1: 6-8 laps
            }

            SessionResultRow(
                position = pos,
                driverNumber = d.number,
                code = d.code,
                driverName = "${d.firstName} ${d.familyName}",
                constructorId = d.constructorId,
                constructorName = d.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = bestLapFormatted,
                laps = lapsCount,
                tyreCompound = TyreCompound.SOFT
            )
        }
    }

    private fun getCircuitTotalRaceLaps(circuitId: String?): Int {
        return when (circuitId?.lowercase()?.trim()) {
            "monaco" -> 78
            "red_bull_ring", "spielberg" -> 71
            "interlagos", "brazil" -> 71
            "zandvoort" -> 72
            "villeneuve", "montreal" -> 70
            "hungaroring", "budapest" -> 70
            "catalunya", "barcelona" -> 66
            "monza" -> 53
            "albert_park", "melbourne" -> 58
            "silverstone" -> 52
            "suzuka" -> 53
            "bahrain", "sakhir" -> 57
            "shanghai" -> 56
            "americas", "cota", "austin" -> 56
            "losail", "qatar" -> 57
            "yas_marina", "abu_dhabi" -> 58
            "jeddah" -> 50
            "baku" -> 51
            "spa", "francorchamps" -> 44
            "las_vegas", "vegas" -> 50
            "rodriguez", "mexico" -> 71
            "marina_bay", "singapore" -> 62
            else -> 57
        }
    }

    private fun generateDeterministicRaceResults(
        grandPrix: GrandPrix,
        session: Session
    ): List<SessionResultRow> {
        val seed = "${grandPrix.season}_${grandPrix.round}_${session.id}".hashCode().toLong()
        val random = java.util.Random(seed)
        val totalLaps = getCircuitTotalRaceLaps(grandPrix.circuitId)
        val baseLapSec = getCircuitBaseLapTimeSeconds(grandPrix.circuitId)

        val scoredDrivers = FALLBACK_2026_GRID.mapIndexed { idx, d ->
            val jitter = (random.nextInt(350) - 175) / 1000f
            val rankScore = (idx * 0.15f) + jitter
            Pair(rankScore, d)
        }.sortedBy { it.first }

        val p1TotalSec = totalLaps * (baseLapSec + 4.2f) + 22.0f + ((random.nextInt(2000)) / 100f)
        val p1TotalTimeFormatted = formatRaceDuration(p1TotalSec)
        val p1FastestLapSec = baseLapSec + 0.5f + ((random.nextInt(800)) / 1000f)

        var accumulatedGapSec = 0f

        return scoredDrivers.mapIndexed { index, (_, d) ->
            val pos = index + 1
            val isP1 = pos == 1
            val isDnf = pos >= 21
            val isLapped = !isDnf && pos >= 15

            if (index > 0 && !isLapped && !isDnf) {
                val gapStep = 1.2f + (random.nextInt(450) / 100f)
                accumulatedGapSec += gapStep
            }

            val timeOrGap = when {
                isP1 -> p1TotalTimeFormatted
                isDnf -> "DNF"
                isLapped -> if (pos >= 19) "+2 Laps" else "+1 Lap"
                else -> String.format(Locale.US, "+%.3fs", accumulatedGapSec)
            }

            val laps = when {
                isDnf -> (totalLaps - 12 - (pos * 3)).coerceAtLeast(5)
                isLapped -> if (pos >= 19) totalLaps - 2 else totalLaps - 1
                else -> totalLaps
            }

            val bestLap = if (isP1) {
                formatLapDuration(p1FastestLapSec)
            } else {
                val driverBest = p1FastestLapSec + (index * 0.08f) + ((random.nextInt(400)) / 1000f)
                formatLapDuration(driverBest)
            }

            val compound = if (pos % 2 == 0) TyreCompound.HARD else TyreCompound.MEDIUM

            SessionResultRow(
                position = pos,
                driverNumber = d.number,
                code = d.code,
                driverName = "${d.firstName} ${d.familyName}",
                constructorId = d.constructorId,
                constructorName = d.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = bestLap,
                laps = laps,
                tyreCompound = compound
            )
        }
    }

    private fun generateDeterministicSprintResults(
        grandPrix: GrandPrix,
        session: Session
    ): List<SessionResultRow> {
        val seed = "${grandPrix.season}_${grandPrix.round}_${session.id}".hashCode().toLong()
        val random = java.util.Random(seed)
        val circuitLaps = getCircuitTotalRaceLaps(grandPrix.circuitId)
        val sprintLaps = (circuitLaps / 3).coerceIn(17, 24)
        val baseLapSec = getCircuitBaseLapTimeSeconds(grandPrix.circuitId)

        val scoredDrivers = FALLBACK_2026_GRID.mapIndexed { idx, d ->
            val jitter = (random.nextInt(300) - 150) / 1000f
            val rankScore = (idx * 0.12f) + jitter
            Pair(rankScore, d)
        }.sortedBy { it.first }

        val p1TotalSec = sprintLaps * (baseLapSec + 2.5f) + ((random.nextInt(1500)) / 100f)
        val p1TimeFormatted = formatRaceDuration(p1TotalSec)
        val p1FastestLap = formatLapDuration(baseLapSec + 0.3f + ((random.nextInt(600)) / 1000f))

        var accumulatedGapSec = 0f

        return scoredDrivers.mapIndexed { index, (_, d) ->
            val pos = index + 1
            val isP1 = pos == 1
            val isDnf = pos == 22

            if (index > 0 && !isDnf) {
                val gapStep = 0.6f + (random.nextInt(250) / 100f)
                accumulatedGapSec += gapStep
            }

            val timeOrGap = when {
                isP1 -> p1TimeFormatted
                isDnf -> "DNF"
                else -> String.format(Locale.US, "+%.3fs", accumulatedGapSec)
            }

            val laps = if (isDnf) sprintLaps - 6 else sprintLaps
            val driverBest = formatLapDuration(baseLapSec + 0.3f + (index * 0.09f) + ((random.nextInt(300)) / 1000f))

            SessionResultRow(
                position = pos,
                driverNumber = d.number,
                code = d.code,
                driverName = "${d.firstName} ${d.familyName}",
                constructorId = d.constructorId,
                constructorName = d.constructorName,
                timeOrGap = timeOrGap,
                bestLapTime = if (isP1) p1FastestLap else driverBest,
                laps = laps,
                tyreCompound = TyreCompound.MEDIUM
            )
        }
    }

    private fun getCircuitBaseLapTimeSeconds(circuitId: String?): Float {
        return when (circuitId?.lowercase()?.trim()) {
            "monaco" -> 72.5f
            "red_bull_ring", "spielberg" -> 65.5f
            "interlagos", "brazil" -> 70.5f
            "zandvoort" -> 71.0f
            "villeneuve", "montreal" -> 72.0f
            "hungaroring", "budapest" -> 76.0f
            "catalunya", "barcelona" -> 77.0f
            "monza" -> 80.0f
            "albert_park", "melbourne" -> 78.5f
            "silverstone" -> 88.0f
            "suzuka" -> 89.0f
            "bahrain", "sakhir" -> 90.0f
            "shanghai" -> 92.5f
            "americas", "cota", "austin" -> 94.5f
            "losail", "qatar" -> 82.0f
            "yas_marina", "abu_dhabi" -> 84.0f
            "jeddah" -> 88.0f
            "baku" -> 101.0f
            "spa", "francorchamps" -> 104.5f
            "las_vegas", "vegas" -> 93.0f
            "rodriguez", "mexico" -> 78.0f
            else -> 91.0f
        }
    }

    private fun parseLapTimeToSeconds(timeStr: String?): Float? {
        if (timeStr.isNullOrBlank()) return null
        val clean = timeStr.trim()
        return try {
            if (clean.contains(":")) {
                val parts = clean.split(":")
                val mins = parts[0].toFloat()
                val secs = parts[1].toFloat()
                mins * 60f + secs
            } else {
                clean.toFloatOrNull()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }


    private fun generateFallbackRadios(driverNumber: Int): List<TeamRadioClip> {
        return listOf(
            TeamRadioClip(
                driverNumber = driverNumber,
                audioUrl = "https://livetiming.formula1.com/static/2026/team_radio/${driverNumber}_1.mp3",
                date = "14:42:10",
                transcript = "Box this lap, box for Hard tyres. Confirm when in pit entry."
            ),
            TeamRadioClip(
                driverNumber = driverNumber,
                audioUrl = "https://livetiming.formula1.com/static/2026/team_radio/${driverNumber}_2.mp3",
                date = "14:28:45",
                transcript = "Tyres feeling good, gap to car ahead is 1.8 seconds. Pushing now."
            ),
            TeamRadioClip(
                driverNumber = driverNumber,
                audioUrl = "https://livetiming.formula1.com/static/2026/team_radio/${driverNumber}_3.mp3",
                date = "14:15:30",
                transcript = "Radio check. Loud and clear. Mode 6 for restart."
            )
        )
    }

    private fun getFallbackOpenF1Session(): OpenF1SessionDto {
        return OpenF1SessionDto(
            session_key = 9642L,
            session_name = "Race",
            session_type = "Race",
            date_start = "2026-03-29T14:00:00Z",
            date_end = "2026-03-29T16:00:00Z",
            meeting_key = 1250L,
            circuit_key = 10L,
            circuit_short_name = "Melbourne",
            country_code = "AUS",
            country_name = "Australia",
            location = "Albert Park",
            year = 2026,
            is_cancelled = false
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
            name.contains("sauber") || name.contains("kick") || name.contains("stake") -> "audi"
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

    private fun formatRaceDuration(seconds: Float): String {
        val totalMillis = Math.round(seconds * 1000f)
        val totalSec = totalMillis / 1000
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        val millis = totalMillis % 1000
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d.%03d", hours, mins, secs, millis)
        } else {
            String.format(Locale.US, "%d:%02d.%03d", mins, secs, millis)
        }
    }

    private data class FallbackDriverSeed(
        val position: Int,
        val positionDiff: Int,
        val number: Int,
        val code: String,
        val firstName: String,
        val familyName: String,
        val constructorId: String,
        val constructorName: String,
        val gapToLeader: String,
        val intervalToAhead: String,
        val lastLap: String,
        val bestLap: String,
        val s1: String,
        val s2: String,
        val s3: String,
        val s1Color: SectorColor,
        val s2Color: SectorColor,
        val s3Color: SectorColor,
        val tyreCompound: TyreCompound,
        val tyreLaps: Int,
        val speed: Int,
        val rpm: Int,
        val gear: Int,
        val throttle: Float,
        val brake: Float,
        val drs: Boolean,
        val inPit: Boolean = false,
        val isOut: Boolean = false,
        val isDnf: Boolean = false,
        val currentLap: Int = 22
    )

    private val FALLBACK_2026_GRID: List<FallbackDriverSeed> = listOf(
        FallbackDriverSeed(
            position = 1, positionDiff = 0, number = 3, code = "VER", firstName = "Max", familyName = "Verstappen",
            constructorId = "red_bull", constructorName = "Red Bull Racing", gapToLeader = "LEADER", intervalToAhead = "-",
            lastLap = "1:31.156", bestLap = "1:31.156", s1 = "26.812", s2 = "37.210", s3 = "27.134",
            s1Color = SectorColor.PURPLE, s2Color = SectorColor.PURPLE, s3Color = SectorColor.PURPLE,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 4, speed = 308, rpm = 11950, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 2, positionDiff = 0, number = 63, code = "RUS", firstName = "George", familyName = "Russell",
            constructorId = "mercedes", constructorName = "Mercedes", gapToLeader = "+0.120s", intervalToAhead = "+0.120s",
            lastLap = "1:31.276", bestLap = "1:31.276", s1 = "26.840", s2 = "37.250", s3 = "27.186",
            s1Color = SectorColor.GREEN, s2Color = SectorColor.GREEN, s3Color = SectorColor.GREEN,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 5, speed = 306, rpm = 11900, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 3, positionDiff = 0, number = 16, code = "LEC", firstName = "Charles", familyName = "Leclerc",
            constructorId = "ferrari", constructorName = "Ferrari", gapToLeader = "+0.243s", intervalToAhead = "+0.123s",
            lastLap = "1:31.399", bestLap = "1:31.399", s1 = "26.885", s2 = "37.280", s3 = "27.234",
            s1Color = SectorColor.GREEN, s2Color = SectorColor.YELLOW, s3Color = SectorColor.GREEN,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 5, speed = 307, rpm = 11920, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 4, positionDiff = 0, number = 81, code = "PIA", firstName = "Oscar", familyName = "Piastri",
            constructorId = "mclaren", constructorName = "McLaren", gapToLeader = "+0.298s", intervalToAhead = "+0.055s",
            lastLap = "1:31.454", bestLap = "1:31.454", s1 = "26.902", s2 = "37.310", s3 = "27.242",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.GREEN, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 6, speed = 309, rpm = 11980, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 5, positionDiff = 0, number = 1, code = "NOR", firstName = "Lando", familyName = "Norris",
            constructorId = "mclaren", constructorName = "McLaren", gapToLeader = "+0.431s", intervalToAhead = "+0.133s",
            lastLap = "1:31.587", bestLap = "1:31.587", s1 = "26.940", s2 = "37.350", s3 = "27.297",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 6, speed = 310, rpm = 12000, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 6, positionDiff = 0, number = 44, code = "HAM", firstName = "Lewis", familyName = "Hamilton",
            constructorId = "ferrari", constructorName = "Ferrari", gapToLeader = "+0.546s", intervalToAhead = "+0.115s",
            lastLap = "1:31.702", bestLap = "1:31.702", s1 = "26.980", s2 = "37.400", s3 = "27.322",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.GREEN, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 5, speed = 305, rpm = 11880, gear = 7,
            throttle = 0.98f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 7, positionDiff = 0, number = 12, code = "ANT", firstName = "Andrea Kimi", familyName = "Antonelli",
            constructorId = "mercedes", constructorName = "Mercedes", gapToLeader = "+0.693s", intervalToAhead = "+0.147s",
            lastLap = "1:31.849", bestLap = "1:31.849", s1 = "27.020", s2 = "37.450", s3 = "27.379",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 5, speed = 306, rpm = 11900, gear = 7,
            throttle = 0.97f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 8, positionDiff = 0, number = 30, code = "LAW", firstName = "Liam", familyName = "Lawson",
            constructorId = "rb", constructorName = "Racing Bulls", gapToLeader = "+1.185s", intervalToAhead = "+0.492s",
            lastLap = "1:32.341", bestLap = "1:32.341", s1 = "27.150", s2 = "37.620", s3 = "27.571",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 6, speed = 304, rpm = 11840, gear = 7,
            throttle = 0.96f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 9, positionDiff = 0, number = 6, code = "HAD", firstName = "Isack", familyName = "Hadjar",
            constructorId = "red_bull", constructorName = "Red Bull Racing", gapToLeader = "SIN TIEMPO", intervalToAhead = "-",
            lastLap = "1:32.450", bestLap = "1:32.450", s1 = "27.200", s2 = "37.680", s3 = "27.570",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 7, speed = 305, rpm = 11860, gear = 7,
            throttle = 0.95f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 10, positionDiff = 0, number = 10, code = "GAS", firstName = "Pierre", familyName = "Gasly",
            constructorId = "alpine", constructorName = "Alpine", gapToLeader = "SIN TIEMPO", intervalToAhead = "-",
            lastLap = "1:32.610", bestLap = "1:32.610", s1 = "27.250", s2 = "37.750", s3 = "27.610",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 7, speed = 303, rpm = 11810, gear = 7,
            throttle = 0.94f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 11, positionDiff = 0, number = 43, code = "COL", firstName = "Franco", familyName = "Colapinto",
            constructorId = "alpine", constructorName = "Alpine", gapToLeader = "+2.093s", intervalToAhead = "+0.908s",
            lastLap = "1:33.249", bestLap = "1:33.249", s1 = "27.380", s2 = "37.950", s3 = "27.919",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 8, speed = 302, rpm = 11780, gear = 7,
            throttle = 0.93f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 12, positionDiff = 0, number = 27, code = "HUL", firstName = "Nico", familyName = "Hülkenberg",
            constructorId = "audi", constructorName = "Audi", gapToLeader = "+2.264s", intervalToAhead = "+0.171s",
            lastLap = "1:33.420", bestLap = "1:33.420", s1 = "27.420", s2 = "38.010", s3 = "27.990",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 9, speed = 301, rpm = 11750, gear = 7,
            throttle = 0.92f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 13, positionDiff = 0, number = 87, code = "BEA", firstName = "Oliver", familyName = "Bearman",
            constructorId = "haas", constructorName = "Haas", gapToLeader = "+2.267s", intervalToAhead = "+0.003s",
            lastLap = "1:33.423", bestLap = "1:33.423", s1 = "27.430", s2 = "38.020", s3 = "27.973",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 9, speed = 301, rpm = 11740, gear = 7,
            throttle = 0.92f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 14, positionDiff = 0, number = 5, code = "BOR", firstName = "Gabriel", familyName = "Bortoleto",
            constructorId = "audi", constructorName = "Audi", gapToLeader = "+2.310s", intervalToAhead = "+0.043s",
            lastLap = "1:33.466", bestLap = "1:33.466", s1 = "27.450", s2 = "38.040", s3 = "27.976",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 10, speed = 301, rpm = 11750, gear = 7,
            throttle = 0.91f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 15, positionDiff = 0, number = 14, code = "ALO", firstName = "Fernando", familyName = "Alonso",
            constructorId = "aston_martin", constructorName = "Aston Martin", gapToLeader = "+2.578s", intervalToAhead = "+0.268s",
            lastLap = "1:33.734", bestLap = "1:33.734", s1 = "27.520", s2 = "38.120", s3 = "28.094",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 10, speed = 300, rpm = 11700, gear = 7,
            throttle = 0.91f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 16, positionDiff = 0, number = 31, code = "OCO", firstName = "Esteban", familyName = "Ocon",
            constructorId = "haas", constructorName = "Haas", gapToLeader = "+3.212s", intervalToAhead = "+0.634s",
            lastLap = "1:34.368", bestLap = "1:34.368", s1 = "27.680", s2 = "38.350", s3 = "28.338",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 11, speed = 299, rpm = 11650, gear = 7,
            throttle = 0.90f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 17, positionDiff = 0, number = 41, code = "LIN", firstName = "Arvid", familyName = "Lindblad",
            constructorId = "rb", constructorName = "Racing Bulls", gapToLeader = "+3.980s", intervalToAhead = "+0.768s",
            lastLap = "1:35.136", bestLap = "1:35.136", s1 = "27.840", s2 = "38.600", s3 = "28.696",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 11, speed = 298, rpm = 11620, gear = 7,
            throttle = 0.89f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 18, positionDiff = 0, number = 18, code = "STR", firstName = "Lance", familyName = "Stroll",
            constructorId = "aston_martin", constructorName = "Aston Martin", gapToLeader = "+4.506s", intervalToAhead = "+0.526s",
            lastLap = "1:35.662", bestLap = "1:35.662", s1 = "27.950", s2 = "38.800", s3 = "28.912",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 12, speed = 297, rpm = 11600, gear = 7,
            throttle = 0.88f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 19, positionDiff = 0, number = 23, code = "ALB", firstName = "Alexander", familyName = "Albon",
            constructorId = "williams", constructorName = "Williams", gapToLeader = "+4.974s", intervalToAhead = "+0.468s",
            lastLap = "1:36.130", bestLap = "1:36.130", s1 = "28.050", s2 = "38.980", s3 = "29.100",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 12, speed = 296, rpm = 11580, gear = 7,
            throttle = 0.87f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 20, positionDiff = 0, number = 11, code = "PER", firstName = "Sergio", familyName = "Pérez",
            constructorId = "cadillac", constructorName = "Cadillac", gapToLeader = "+5.604s", intervalToAhead = "+0.630s",
            lastLap = "1:36.760", bestLap = "1:36.760", s1 = "28.180", s2 = "39.200", s3 = "29.380",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 13, speed = 295, rpm = 11550, gear = 7,
            throttle = 0.86f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 21, positionDiff = 0, number = 77, code = "BOT", firstName = "Valtteri", familyName = "Bottas",
            constructorId = "cadillac", constructorName = "Cadillac", gapToLeader = "+5.712s", intervalToAhead = "+0.108s",
            lastLap = "1:36.868", bestLap = "1:36.868", s1 = "28.210", s2 = "39.250", s3 = "29.408",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 13, speed = 295, rpm = 11540, gear = 7,
            throttle = 0.85f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 22, positionDiff = 0, number = 55, code = "SAI", firstName = "Carlos", familyName = "Sainz",
            constructorId = "williams", constructorName = "Williams", gapToLeader = "+6.220s", intervalToAhead = "+0.508s",
            lastLap = "1:37.376", bestLap = "1:37.376", s1 = "28.320", s2 = "39.420", s3 = "29.636",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 14, speed = 294, rpm = 11500, gear = 7,
            throttle = 0.84f, brake = 0.0f, drs = false
        )
    )
}

