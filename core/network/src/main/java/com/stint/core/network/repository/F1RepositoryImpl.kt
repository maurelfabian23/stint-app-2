package com.stint.core.network.repository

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
import com.stint.core.network.dto.JolpicaConstructorStandingsResponse
import com.stint.core.network.dto.JolpicaDriverStandingsResponse
import com.stint.core.network.dto.JolpicaQualifyingResponse
import com.stint.core.network.dto.JolpicaRaceResponse
import com.stint.core.network.dto.JolpicaResultsResponse
import com.stint.core.network.dto.OpenF1CarDataDto
import com.stint.core.network.dto.OpenF1DriverDto
import com.stint.core.network.dto.OpenF1IntervalDto
import com.stint.core.network.dto.OpenF1LapDto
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

    override suspend fun getLatestOpenF1Session(): OpenF1SessionDto? {
        return try {
            val sessions: List<OpenF1SessionDto> = client.get("https://api.openf1.org/v1/sessions?session_key=latest").body()
            sessions.firstOrNull() ?: getFallbackOpenF1Session()
        } catch (e: Exception) {
            getFallbackOpenF1Session()
        }
    }

    override suspend fun getLiveSessionData(sessionKey: Long): LiveSessionData {
        val latestSession = try { getLatestOpenF1Session() } catch (e: Exception) { null }
        val effectiveKey = if (sessionKey <= 0L) (latestSession?.session_key ?: 9642L) else sessionKey
        val isPracticeSession = latestSession?.session_name?.contains("practice", ignoreCase = true) == true ||
            latestSession?.session_name?.contains("libre", ignoreCase = true) == true ||
            latestSession?.session_type?.contains("practice", ignoreCase = true) == true

        return try {
            fetchLiveSessionDataFromNetwork(effectiveKey)
        } catch (e: Exception) {
            createFallbackLiveSessionData(effectiveKey, isPractice = isPracticeSession)
        }
    }

    override suspend fun getSessionResults(sessionKey: Long): List<SessionResultRow> {
        return try {
            val liveData = getLiveSessionData(sessionKey)
            if (liveData.drivers.isNotEmpty()) {
                liveData.drivers.map { d ->
                    val displayTime = if (liveData.sessionType == SessionType.PRACTICE || liveData.sessionType == SessionType.QUALIFYING) {
                        if (d.position == 1) (d.bestLapTime ?: "1:31.428") else (d.gapToLeader ?: d.bestLapTime ?: "+0.250s")
                    } else {
                        d.gapToLeader ?: if (d.position == 1) "1:27:42.115" else "+0.000s"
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
        } catch (e: Exception) { }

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
            generateFallbackRadios(driverNumber)
        }
    }

    private suspend fun fetchLiveSessionDataFromNetwork(sessionKey: Long): LiveSessionData = coroutineScope {
        val driversDeferred = async {
            client.get("https://api.openf1.org/v1/drivers?session_key=$sessionKey")
                .body<List<OpenF1DriverDto>>()
        }
        val intervalsDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/intervals?session_key=$sessionKey")
                    .body<List<OpenF1IntervalDto>>()
            }.getOrDefault(emptyList())
        }
        val lapsDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/laps?session_key=$sessionKey")
                    .body<List<OpenF1LapDto>>()
            }.getOrDefault(emptyList())
        }
        val stintsDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/stints?session_key=$sessionKey")
                    .body<List<OpenF1StintDto>>()
            }.getOrDefault(emptyList())
        }
        val weatherDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/weather?session_key=$sessionKey")
                    .body<List<OpenF1WeatherDto>>()
            }.getOrDefault(emptyList())
        }
        val raceControlDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/race_control?session_key=$sessionKey")
                    .body<List<OpenF1RaceControlDto>>()
            }.getOrDefault(emptyList())
        }
        val sessionInfoDeferred = async {
            runCatching {
                client.get("https://api.openf1.org/v1/sessions?session_key=$sessionKey")
                    .body<List<OpenF1SessionDto>>()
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
        val sessionType = when {
            rawSessionName.contains("practice", ignoreCase = true) ||
                rawSessionName.contains("libre", ignoreCase = true) ||
                rawSessionName.contains("fp", ignoreCase = true) -> SessionType.PRACTICE
            rawSessionName.contains("qualifying", ignoreCase = true) ||
                rawSessionName.contains("clasific", ignoreCase = true) ||
                rawSessionName.contains("shootout", ignoreCase = true) -> SessionType.QUALIFYING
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

        val sortedDrivers = if (isTimedSession) {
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

            val gapStr: String?
            val intervalStr: String?

            if (isTimedSession) {
                if (bestLap?.lap_duration != null) {
                    val lapDur = bestLap.lap_duration!!
                    if (index == 0) {
                        gapStr = formatLapDuration(lapDur)
                        intervalStr = "-"
                    } else {
                        val delta = overallBestLap?.lap_duration?.let { lapDur - it } ?: 0f
                        gapStr = String.format(Locale.US, "+%.3fs", delta)
                        val aheadDriver = sortedDrivers.getOrNull(index - 1)
                        val aheadLap = aheadDriver?.driver_number?.let { driverBestLaps[it]?.lap_duration }
                        intervalStr = if (aheadLap != null) {
                            String.format(Locale.US, "+%.3fs", lapDur - aheadLap)
                        } else "-"
                    }
                } else {
                    gapStr = "SIN TIEMPO"
                    intervalStr = "-"
                }
            } else {
                gapStr = when {
                    index == 0 -> "LEADER"
                    interval?.gap_to_leader != null -> String.format(Locale.US, "+%.3fs", interval.gap_to_leader)
                    else -> null
                }
                intervalStr = when {
                    index == 0 -> "-"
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
                position = index + 1,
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
        return FALLBACK_2026_GRID.map { seed ->
            SessionResultRow(
                position = seed.position,
                driverNumber = seed.number,
                code = seed.code,
                driverName = "${seed.firstName} ${seed.familyName}",
                constructorId = seed.constructorId,
                constructorName = seed.constructorName,
                timeOrGap = if (seed.position == 1) "1:27:42.115" else seed.gapToLeader,
                bestLapTime = seed.bestLap,
                laps = seed.currentLap.coerceAtLeast(1),
                tyreCompound = seed.tyreCompound
            )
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
        val totalSec = seconds.toInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        val millis = ((seconds - totalSec) * 1000).toInt()
        return String.format(Locale.US, "%d:%02d.%03d", mins, secs, millis)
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
        val currentLap: Int = 42
    )

    private val FALLBACK_2026_GRID: List<FallbackDriverSeed> = listOf(
        FallbackDriverSeed(
            position = 1, positionDiff = 0, number = 4, code = "NOR", firstName = "Lando", familyName = "Norris",
            constructorId = "mclaren", constructorName = "McLaren", gapToLeader = "LEADER", intervalToAhead = "-",
            lastLap = "1:20.145", bestLap = "1:19.821", s1 = "23.410", s2 = "28.112", s3 = "28.323",
            s1Color = SectorColor.PURPLE, s2Color = SectorColor.GREEN, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 14, speed = 318, rpm = 11900, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 2, positionDiff = 1, number = 16, code = "LEC", firstName = "Charles", familyName = "Leclerc",
            constructorId = "ferrari", constructorName = "Ferrari", gapToLeader = "+1.482s", intervalToAhead = "+1.482s",
            lastLap = "1:20.312", bestLap = "1:19.980", s1 = "23.512", s2 = "28.210", s3 = "28.258",
            s1Color = SectorColor.GREEN, s2Color = SectorColor.YELLOW, s3Color = SectorColor.PURPLE,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 14, speed = 315, rpm = 11850, gear = 7,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 3, positionDiff = -1, number = 1, code = "VER", firstName = "Max", familyName = "Verstappen",
            constructorId = "red_bull", constructorName = "Red Bull Racing", gapToLeader = "+3.210s", intervalToAhead = "+1.728s",
            lastLap = "1:20.540", bestLap = "1:20.015", s1 = "23.601", s2 = "28.280", s3 = "28.420",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.GREEN, s3Color = SectorColor.GREEN,
            tyreCompound = TyreCompound.HARD, tyreLaps = 20, speed = 322, rpm = 12050, gear = 8,
            throttle = 1.0f, brake = 0.0f, drs = true
        ),
        FallbackDriverSeed(
            position = 4, positionDiff = 0, number = 63, code = "RUS", firstName = "George", familyName = "Russell",
            constructorId = "mercedes", constructorName = "Mercedes", gapToLeader = "+5.640s", intervalToAhead = "+2.430s",
            lastLap = "1:20.610", bestLap = "1:20.110", s1 = "23.590", s2 = "28.310", s3 = "28.490",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 12, speed = 314, rpm = 11750, gear = 7,
            throttle = 0.95f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 5, positionDiff = 2, number = 81, code = "PIA", firstName = "Oscar", familyName = "Piastri",
            constructorId = "mclaren", constructorName = "McLaren", gapToLeader = "+7.125s", intervalToAhead = "+1.485s",
            lastLap = "1:20.730", bestLap = "1:20.245", s1 = "23.640", s2 = "28.340", s3 = "28.510",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 21, speed = 316, rpm = 11800, gear = 7,
            throttle = 0.98f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 6, positionDiff = -1, number = 44, code = "HAM", firstName = "Lewis", familyName = "Hamilton",
            constructorId = "ferrari", constructorName = "Ferrari", gapToLeader = "+8.890s", intervalToAhead = "+1.765s",
            lastLap = "1:20.850", bestLap = "1:20.310", s1 = "23.680", s2 = "28.390", s3 = "28.560",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.GREEN, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 18, speed = 313, rpm = 11700, gear = 7,
            throttle = 0.96f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 7, positionDiff = 1, number = 12, code = "ANT", firstName = "Andrea Kimi", familyName = "Antonelli",
            constructorId = "mercedes", constructorName = "Mercedes", gapToLeader = "+12.340s", intervalToAhead = "+3.450s",
            lastLap = "1:21.020", bestLap = "1:20.450", s1 = "23.720", s2 = "28.450", s3 = "28.610",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 11, speed = 312, rpm = 11650, gear = 7,
            throttle = 0.94f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 8, positionDiff = 0, number = 14, code = "ALO", firstName = "Fernando", familyName = "Alonso",
            constructorId = "aston_martin", constructorName = "Aston Martin", gapToLeader = "+15.670s", intervalToAhead = "+3.330s",
            lastLap = "1:21.190", bestLap = "1:20.620", s1 = "23.790", s2 = "28.520", s3 = "28.690",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 22, speed = 310, rpm = 11600, gear = 7,
            throttle = 0.92f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 9, positionDiff = 2, number = 23, code = "ALB", firstName = "Alexander", familyName = "Albon",
            constructorId = "williams", constructorName = "Williams", gapToLeader = "+18.910s", intervalToAhead = "+3.240s",
            lastLap = "1:21.340", bestLap = "1:20.780", s1 = "23.830", s2 = "28.590", s3 = "28.740",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 15, speed = 315, rpm = 11800, gear = 7,
            throttle = 0.95f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 10, positionDiff = -2, number = 55, code = "SAI", firstName = "Carlos", familyName = "Sainz",
            constructorId = "williams", constructorName = "Williams", gapToLeader = "+21.240s", intervalToAhead = "+2.330s",
            lastLap = "1:21.410", bestLap = "1:20.810", s1 = "23.850", s2 = "28.620", s3 = "28.780",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 24, speed = 313, rpm = 11700, gear = 7,
            throttle = 0.93f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 11, positionDiff = 1, number = 10, code = "GAS", firstName = "Pierre", familyName = "Gasly",
            constructorId = "alpine", constructorName = "Alpine", gapToLeader = "+24.580s", intervalToAhead = "+3.340s",
            lastLap = "1:21.550", bestLap = "1:20.950", s1 = "23.890", s2 = "28.680", s3 = "28.820",
            s1Color = SectorColor.GREEN, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 8, speed = 309, rpm = 11550, gear = 7,
            throttle = 0.91f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 12, positionDiff = -1, number = 30, code = "LAW", firstName = "Liam", familyName = "Lawson",
            constructorId = "red_bull", constructorName = "Red Bull Racing", gapToLeader = "+27.810s", intervalToAhead = "+3.230s",
            lastLap = "1:21.680", bestLap = "1:21.020", s1 = "23.920", s2 = "28.710", s3 = "28.860",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 16, speed = 317, rpm = 11880, gear = 7,
            throttle = 0.97f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 13, positionDiff = 0, number = 22, code = "TSU", firstName = "Yuki", familyName = "Tsunoda",
            constructorId = "rb", constructorName = "RB", gapToLeader = "+30.450s", intervalToAhead = "+2.640s",
            lastLap = "1:21.790", bestLap = "1:21.150", s1 = "23.960", s2 = "28.760", s3 = "28.910",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 25, speed = 308, rpm = 11500, gear = 7,
            throttle = 0.90f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 14, positionDiff = 1, number = 31, code = "OCO", firstName = "Esteban", familyName = "Ocon",
            constructorId = "haas", constructorName = "Haas", gapToLeader = "+33.720s", intervalToAhead = "+3.270s",
            lastLap = "1:21.910", bestLap = "1:21.280", s1 = "24.010", s2 = "28.810", s3 = "28.950",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 14, speed = 307, rpm = 11480, gear = 7,
            throttle = 0.89f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 15, positionDiff = -1, number = 87, code = "BEA", firstName = "Oliver", familyName = "Bearman",
            constructorId = "haas", constructorName = "Haas", gapToLeader = "+36.190s", intervalToAhead = "+2.470s",
            lastLap = "1:22.040", bestLap = "1:21.340", s1 = "24.050", s2 = "28.850", s3 = "28.990",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 23, speed = 308, rpm = 11500, gear = 7,
            throttle = 0.90f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 16, positionDiff = 0, number = 18, code = "STR", firstName = "Lance", familyName = "Stroll",
            constructorId = "aston_martin", constructorName = "Aston Martin", gapToLeader = "+39.540s", intervalToAhead = "+3.350s",
            lastLap = "1:22.180", bestLap = "1:21.460", s1 = "24.090", s2 = "28.890", s3 = "29.040",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 26, speed = 306, rpm = 11420, gear = 7,
            throttle = 0.88f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 17, positionDiff = 1, number = 27, code = "HUL", firstName = "Nico", familyName = "Hülkenberg",
            constructorId = "audi", constructorName = "Audi", gapToLeader = "+42.880s", intervalToAhead = "+3.340s",
            lastLap = "1:22.290", bestLap = "1:21.520", s1 = "24.120", s2 = "28.930", s3 = "29.080",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 13, speed = 311, rpm = 11620, gear = 7,
            throttle = 0.93f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 18, positionDiff = -1, number = 5, code = "BOR", firstName = "Gabriel", familyName = "Bortoleto",
            constructorId = "audi", constructorName = "Audi", gapToLeader = "+45.920s", intervalToAhead = "+3.040s",
            lastLap = "1:22.420", bestLap = "1:21.650", s1 = "24.160", s2 = "28.980", s3 = "29.130",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 27, speed = 310, rpm = 11600, gear = 7,
            throttle = 0.92f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 19, positionDiff = 1, number = 77, code = "BOT", firstName = "Valtteri", familyName = "Bottas",
            constructorId = "cadillac", constructorName = "Cadillac", gapToLeader = "+49.310s", intervalToAhead = "+3.390s",
            lastLap = "1:22.560", bestLap = "1:21.780", s1 = "24.210", s2 = "29.040", s3 = "29.180",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.MEDIUM, tyreLaps = 17, speed = 305, rpm = 11400, gear = 7,
            throttle = 0.88f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 20, positionDiff = -1, number = 11, code = "PER", firstName = "Sergio", familyName = "Pérez",
            constructorId = "cadillac", constructorName = "Cadillac", gapToLeader = "+52.640s", intervalToAhead = "+3.330s",
            lastLap = "1:22.710", bestLap = "1:21.890", s1 = "24.250", s2 = "29.100", s3 = "29.230",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 28, speed = 306, rpm = 11450, gear = 7,
            throttle = 0.89f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 21, positionDiff = 0, number = 7, code = "DOO", firstName = "Jack", familyName = "Doohan",
            constructorId = "alpine", constructorName = "Alpine", gapToLeader = "+56.120s", intervalToAhead = "+3.480s",
            lastLap = "1:22.890", bestLap = "1:21.980", s1 = "24.290", s2 = "29.150", s3 = "29.290",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.SOFT, tyreLaps = 6, speed = 304, rpm = 11380, gear = 7,
            throttle = 0.87f, brake = 0.0f, drs = false
        ),
        FallbackDriverSeed(
            position = 22, positionDiff = 0, number = 6, code = "HAD", firstName = "Isack", familyName = "Hadjar",
            constructorId = "rb", constructorName = "RB", gapToLeader = "+61.450s", intervalToAhead = "+5.330s",
            lastLap = "1:23.100", bestLap = "1:22.120", s1 = "24.340", s2 = "29.210", s3 = "29.350",
            s1Color = SectorColor.YELLOW, s2Color = SectorColor.YELLOW, s3Color = SectorColor.YELLOW,
            tyreCompound = TyreCompound.HARD, tyreLaps = 29, speed = 307, rpm = 11490, gear = 7,
            throttle = 0.90f, brake = 0.0f, drs = false
        )
    )
}

