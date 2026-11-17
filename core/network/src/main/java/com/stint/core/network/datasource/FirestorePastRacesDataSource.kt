package com.stint.core.network.datasource

import kotlinx.coroutines.CancellationException
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.stint.core.model.PastRace
import com.stint.core.model.PastRaceResult
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Extension to await Google Play Tasks in coroutines safely with cancellation support.
 */
suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exception ->
        if (cont.isActive) cont.resumeWithException(exception)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}

/**
 * Cloud Firestore implementation to retrieve past completed Grand Prix results
 * for a season from the 'races_<season>' collection.
 */
class FirestorePastRacesDataSource(
    private val firestoreProvider: () -> FirebaseFirestore? = {
        try {
            FirebaseFirestore.getInstance()
        } catch (e: Throwable) {
            null
        }
    }
) : PastRacesDataSource {

    private val cache = ConcurrentHashMap<String, List<PastRace>>()

    override suspend fun getPastRaces(season: String, forceRefresh: Boolean): List<PastRace> {
        if (!forceRefresh) {
            val cached = cache[season]
            if (!cached.isNullOrEmpty()) {
                return cached
            }
        }

        val firestore = try { firestoreProvider() } catch (e: Throwable) { null } ?: return cache[season] ?: emptyList()
        val collectionName = "races_$season"

        return try {
            val querySnapshot = firestore.collection(collectionName).get().awaitTask()
            val races = querySnapshot.documents.mapNotNull { doc ->
                parseDocument(doc, season)
            }.sortedBy { it.round }

            if (races.isNotEmpty()) {
                cache[season] = races
            }
            races
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            cache[season] ?: emptyList()
        }
    }

    override suspend fun getPastRaceByRound(round: Int, season: String, forceRefresh: Boolean): PastRace? {
        if (!forceRefresh) {
            val cached = cache[season]?.firstOrNull { it.round == round }
            if (cached != null) return cached
        }

        val allRaces = getPastRaces(season, forceRefresh = forceRefresh)
        val fromAll = allRaces.firstOrNull { it.round == round }
        if (fromAll != null) return fromAll

        // Direct single-document point lookup fallback
        val firestore = try { firestoreProvider() } catch (e: Throwable) { null } ?: return null
        return try {
            val docName = String.format(Locale.US, "round_%02d", round)
            val doc = firestore.collection("races_$season").document(docName).get().awaitTask()
            if (doc.exists()) {
                parseDocument(doc, season)
            } else {
                val fallbackDoc = firestore.collection("races_$season").document("round_$round").get().awaitTask()
                if (fallbackDoc.exists()) parseDocument(fallbackDoc, season) else null
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    /** [requestedSeason] is used only when the document does not state its own season. */
    internal fun parseDocument(doc: DocumentSnapshot, requestedSeason: String): PastRace? {
        if (!doc.exists()) return null
        val season = doc.getString("season") ?: requestedSeason
        val round = (doc.get("round") as? Number)?.toInt()
            ?: doc.getString("round")?.toIntOrNull()
            ?: doc.id.replace("round_", "").toIntOrNull()
            ?: return null

        val raceName = doc.getString("raceName") ?: doc.id
        val circuitId = doc.getString("circuitId") ?: ""
        val circuitName = doc.getString("circuitName") ?: ""
        val country = doc.getString("country") ?: ""
        val locality = doc.getString("locality") ?: ""
        val date = doc.getString("date") ?: ""
        val rawTime = doc.getString("time")
        val time = rawTime?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val resultsCount = (doc.get("resultsCount") as? Number)?.toInt() ?: 0

        val rawResults = (doc.get("results") as? List<*>) ?: emptyList<Any?>()

        val parsedResults = rawResults.mapNotNull { item ->
            @Suppress("UNCHECKED_CAST")
            (item as? Map<String, Any?>)?.let { parseResultMap(it) }
        }.sortedBy { it.position }

        return PastRace(
            season = season,
            round = round,
            raceName = raceName,
            circuitId = circuitId,
            circuitName = circuitName,
            country = country,
            locality = locality,
            date = date,
            time = time,
            resultsCount = if (resultsCount > 0) resultsCount else parsedResults.size,
            results = parsedResults
        )
    }

    internal fun parseResultMap(map: Map<String, Any?>): PastRaceResult? {
        return try {
            val position = (map["position"] as? Number)?.toInt()
                ?: (map["position"] as? String)?.toIntOrNull()
                ?: 0
            val positionText = (map["positionText"] as? String) ?: position.toString()
            val points = (map["points"] as? Number)?.toFloat()
                ?: (map["points"] as? String)?.toFloatOrNull()
                ?: 0f
            val driverId = (map["driverId"] as? String) ?: ""
            val permanentNumber = (map["permanentNumber"] as? String)
                ?: (map["permanentNumber"] as? Number)?.toString()
                ?: ""
            val driverCode = (map["driverCode"] as? String) ?: ""
            val givenName = (map["givenName"] as? String) ?: ""
            val familyName = (map["familyName"] as? String) ?: ""
            val fullName = (map["fullName"] as? String)?.takeIf { it.isNotBlank() }
                ?: "$givenName $familyName".trim()
            val constructorId = (map["constructorId"] as? String) ?: ""
            val constructorName = (map["constructorName"] as? String) ?: ""
            val grid = (map["grid"] as? Number)?.toInt()
                ?: (map["grid"] as? String)?.toIntOrNull()
                ?: 0
            val laps = (map["laps"] as? Number)?.toInt()
                ?: (map["laps"] as? String)?.toIntOrNull()
                ?: 0
            val status = (map["status"] as? String) ?: "Finished"
            val time = (map["time"] as? String)?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val fastestLapRank = (map["fastestLapRank"] as? Number)?.toInt()
                ?: (map["fastestLapRank"] as? String)?.toIntOrNull()
            val fastestLapTime = (map["fastestLapTime"] as? String)?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

            PastRaceResult(
                position = position,
                positionText = positionText,
                points = points,
                driverId = driverId,
                permanentNumber = permanentNumber,
                driverCode = driverCode,
                givenName = givenName,
                familyName = familyName,
                fullName = fullName,
                constructorId = constructorId,
                constructorName = constructorName,
                grid = grid,
                laps = laps,
                status = status,
                time = time,
                fastestLapRank = fastestLapRank,
                fastestLapTime = fastestLapTime
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }
}
