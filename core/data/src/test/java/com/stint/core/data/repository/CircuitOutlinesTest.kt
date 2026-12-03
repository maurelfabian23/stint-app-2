package com.stint.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/** The outlines shipped with the app (regenerate them with `scripts/generate_circuits.mjs`). */
class CircuitOutlinesTest {

    /** Jolpica `circuitId` of every round of the 2026 calendar. */
    private val calendar2026 = listOf(
        "albert_park", "shanghai", "suzuka", "miami", "villeneuve", "monaco", "catalunya", "red_bull_ring",
        "silverstone", "spa", "hungaroring", "zandvoort", "monza", "madring", "baku", "sepang", "marina_bay",
        "americas", "rodriguez", "interlagos", "vegas", "losail", "yas_marina"
    )

    /** Circuits raced in 2023-2025 that are not on the 2026 calendar. */
    private val earlierSeasons = listOf("bahrain", "jeddah", "imola")

    private fun asset(id: String) = File("src/main/assets/circuits/$id.json")

    @Test
    fun everyCircuitOfTheSeason_hasAnOutline() {
        assertEquals(emptyList<String>(), (calendar2026 + earlierSeasons).filterNot { asset(it).isFile })
    }

    @Test
    fun everyOutline_isAClosedLoopInsideItsBox() {
        for (id in calendar2026 + earlierSeasons) {
            val outline = parseCircuitOutline(asset(id).readText())

            assertEquals(id, outline.circuitId)
            assertEquals(id, 360, outline.points.size)
            assertTrue(id, outline.points.all { it.x in 0f..outline.width && it.y in 0f..outline.height })
            assertEquals("$id: the longest side fills the box", 1000f, maxOf(outline.width, outline.height), 1f)
            // No jump anywhere, including from the last point back to the start line.
            val steps = outline.points.indices.map { i ->
                val a = outline.points[i]
                val b = outline.points[(i + 1) % outline.points.size]
                hypot(b.x - a.x, b.y - a.y)
            }
            assertTrue("$id: gap of ${steps.max()}", steps.max() < steps.average() * 3)
            assertEquals(id, 3, outline.sectorStarts.size)
            assertTrue(id, outline.sectorStarts == outline.sectorStarts.sorted() && outline.sectorStarts.last() < 360)
        }
    }
}
