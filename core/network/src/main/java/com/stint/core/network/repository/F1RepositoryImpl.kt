package com.stint.core.network.repository

import com.stint.core.common.result.Result
import com.stint.core.common.result.asResult
import com.stint.core.common.time.TimeUtils
import com.stint.core.database.StintDatabase
import com.stint.core.database.policy.CachePolicy
import com.stint.core.model.ConstructorStanding
import com.stint.core.model.DriverStanding
import com.stint.core.model.GrandPrix
import com.stint.core.model.HomeDashboardData
import com.stint.core.model.RaceResult
import com.stint.core.model.Session
import com.stint.core.network.client.StintHttpClient
import com.stint.core.network.dto.JolpicaConstructorStandingsResponse
import com.stint.core.network.dto.JolpicaDriverStandingsResponse
import com.stint.core.network.dto.JolpicaQualifyingResponse
import com.stint.core.network.dto.JolpicaRaceResponse
import com.stint.core.network.dto.JolpicaResultsResponse
import com.stint.core.network.dto.OpenF1DriverDto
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

class F1RepositoryImpl internal constructor(
    private val client: HttpClient,
    private val databaseProvider: () -> StintDatabase? = {
        if (StintDatabase.hasInstance()) StintDatabase.getInstance() else null
    }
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CALENDAR, CachePolicy.TTL_CALENDAR_MS)
            fresh
        } catch (e: Exception) {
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CALENDAR, CachePolicy.TTL_CALENDAR_MS)
            emit(fresh)
        } catch (e: Exception) {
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
            val race = response.MRData.RaceTable.Races.firstOrNull() ?: return null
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
        } catch (e: Exception) {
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_DRIVER_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            emit(fresh)
        } catch (e: Exception) {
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CONSTRUCTOR_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            emit(fresh)
        } catch (e: Exception) {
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_DRIVER_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            fresh
        } catch (e: Exception) {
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
            db?.cacheMetadataDao?.updateSync(CachePolicy.KEY_CONSTRUCTOR_STANDINGS, CachePolicy.TTL_STANDINGS_MS)
            fresh
        } catch (e: Exception) {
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
}
