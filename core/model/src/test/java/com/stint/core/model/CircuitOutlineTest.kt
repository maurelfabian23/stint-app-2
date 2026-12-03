package com.stint.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class CircuitOutlineTest {

    private val identity = CircuitTransform(angle = 0f, minX = 0f, maxY = 10f, scale = 1f)

    private fun outline(vararg points: CircuitPoint) =
        CircuitOutline("test", 10f, 10f, points.toList(), emptyList(), 2026, identity)

    @Test
    fun direction_isReadFromTheOrderOfThePoints() {
        // Screen coordinates (y down): right, then down, then left is clockwise.
        val square = arrayOf(CircuitPoint(0f, 0f), CircuitPoint(10f, 0f), CircuitPoint(10f, 10f), CircuitPoint(0f, 10f))

        assertTrue(outline(*square).isClockwise)
        assertFalse(outline(*square.reversedArray()).isClockwise)
    }

    @Test
    fun transform_rotatesThenScalesAndFlipsTheY() {
        val quarterTurn = CircuitTransform(angle = (PI / 2).toFloat(), minX = -20f, maxY = 10f, scale = 2f)

        // (10, 20) rotated 90 degrees is (-20, 10).
        val point = quarterTurn.apply(10f, 20f)

        assertEquals(0f, point.x, 0.001f)
        assertEquals(0f, point.y, 0.001f)
    }
}
