package com.stint.core.data.repository

import android.content.Context
import com.stint.core.model.CircuitOutline
import com.stint.core.model.CircuitPoint
import com.stint.core.model.CircuitTransform
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/** Circuit outlines shipped with the app (`assets/circuits`, see `scripts/generate_circuits.mjs`). */
internal fun interface CircuitOutlineSource {
    /** `null` when there is no outline for this circuit: a generic shape is never substituted. */
    fun load(circuitId: String): CircuitOutline?
}

internal class AssetCircuitOutlines(private val context: Context) : CircuitOutlineSource {

    private val cache = ConcurrentHashMap<String, CircuitOutline>()

    override fun load(circuitId: String): CircuitOutline? {
        // Jolpica ids only: never let an API value name an arbitrary path.
        if (!VALID_ID.matches(circuitId)) return null
        cache[circuitId]?.let { return it }
        return runCatching {
            context.assets.open("circuits/$circuitId.json").bufferedReader().use { parseCircuitOutline(it.readText()) }
        }.getOrNull()?.also { cache[circuitId] = it }
    }

    private companion object {
        val VALID_ID = Regex("[a-z0-9_]+")
    }
}

@Serializable
private data class OutlineDocument(
    val circuitId: String,
    val source: OutlineSourceDocument,
    val width: Float,
    val height: Float,
    val sectorStarts: List<Int> = emptyList(),
    val transform: TransformDocument,
    val points: List<List<Float>>
)

@Serializable
private data class OutlineSourceDocument(val season: Int)

@Serializable
private data class TransformDocument(val angle: Float, val minX: Float, val maxY: Float, val scale: Float)

private val outlineJson = Json { ignoreUnknownKeys = true }

internal fun parseCircuitOutline(text: String): CircuitOutline {
    val document = outlineJson.decodeFromString(OutlineDocument.serializer(), text)
    return CircuitOutline(
        circuitId = document.circuitId,
        width = document.width,
        height = document.height,
        points = document.points.map { (x, y) -> CircuitPoint(x, y) },
        sectorStarts = document.sectorStarts,
        sourceSeason = document.source.season,
        transform = with(document.transform) { CircuitTransform(angle, minX, maxY, scale) }
    )
}
