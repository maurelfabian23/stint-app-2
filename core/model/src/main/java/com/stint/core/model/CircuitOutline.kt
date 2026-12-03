package com.stint.core.model

import kotlin.math.cos
import kotlin.math.sin

/** A point of an outline, in the outline's own box: origin top-left, y downwards. */
data class CircuitPoint(val x: Float, val y: Float)

/** How raw track coordinates (the system of the live-timing feed) map into the outline's box. */
data class CircuitTransform(
    /** Rotation in radians applied to the raw coordinates. */
    val angle: Float,
    val minX: Float,
    val maxY: Float,
    val scale: Float
) {
    fun apply(rawX: Float, rawY: Float): CircuitPoint {
        val x = rawX * cos(angle) - rawY * sin(angle)
        val y = rawX * sin(angle) + rawY * cos(angle)
        return CircuitPoint((x - minX) * scale, (maxY - y) * scale)
    }
}

/** Shape of a circuit, built from real GPS positions. */
data class CircuitOutline(
    val circuitId: String,
    val width: Float,
    val height: Float,
    /** Closed loop in driving order; the first point is the start/finish line. */
    val points: List<CircuitPoint>,
    /** Index of the first point of each of the three sectors; empty when unknown. */
    val sectorStarts: List<Int>,
    /** Season the positions were recorded in. */
    val sourceSeason: Int,
    val transform: CircuitTransform
) {
    /** On screen (y downwards) a positive shoelace sum means the cars run clockwise. */
    val isClockwise: Boolean
        get() = points.indices.sumOf { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            (a.x * b.y - b.x * a.y).toDouble()
        } > 0
}
