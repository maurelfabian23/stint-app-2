package com.stint.feature.calendar.util

import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class CalendarDateUtilsTest {

    @Test
    fun getMonthName_returnsCorrectSpanishMonth() {
        assertEquals("Marzo", CalendarDateUtils.getMonthName(YearMonth.of(2026, 3)))
        assertEquals("Abril", CalendarDateUtils.getMonthName(YearMonth.of(2026, 4)))
        assertEquals("Diciembre", CalendarDateUtils.getMonthName(YearMonth.of(2026, 12)))
    }

    @Test
    fun getShortMonthName_returnsCorrectShortName() {
        assertEquals("MAR", CalendarDateUtils.getShortMonthName(YearMonth.of(2026, 3)))
        assertEquals("ABR", CalendarDateUtils.getShortMonthName(YearMonth.of(2026, 4)))
    }

    @Test
    fun getFlagEmoji_returnsCorrectFlags() {
        assertEquals("🇦🇺", CalendarDateUtils.getFlagEmoji("Australia"))
        assertEquals("🇮🇹", CalendarDateUtils.getFlagEmoji("Italy"))
        assertEquals("🇲🇨", CalendarDateUtils.getFlagEmoji("Monaco"))
        assertEquals("🇪🇸", CalendarDateUtils.getFlagEmoji("Spain"))
        assertEquals("🇬🇧", CalendarDateUtils.getFlagEmoji("UK"))
        assertEquals("🇺🇸", CalendarDateUtils.getFlagEmoji("United States"))
    }

    @Test
    fun formatGrandPrixDateRange_sameMonth_formatsRange() {
        val gp = GrandPrix(
            season = "2026",
            round = "1",
            raceName = "Australian GP",
            circuitId = "albert_park",
            circuitName = "Albert Park",
            locality = "Melbourne",
            country = "Australia",
            raceDate = "2026-03-22",
            raceTime = "04:00:00Z",
            raceInstant = Instant.parse("2026-03-22T04:00:00Z"),
            sessions = listOf(
                Session("fp1", "Práctica 1", "FP1", Instant.parse("2026-03-20T01:30:00Z")),
                Session("race", "Carrera", "Carrera", Instant.parse("2026-03-22T04:00:00Z"))
            )
        )

        val range = CalendarDateUtils.formatGrandPrixDateRange(gp)
        assertTrue(range.contains("MAR"))
        assertTrue(range.contains("22"))
    }

    @Test
    fun groupSessionsByDate_groupsProperly() {
        val s1 = Session("fp1", "FP1", "FP1", Instant.parse("2026-03-20T01:30:00Z"))
        val s2 = Session("fp2", "FP2", "FP2", Instant.parse("2026-03-20T05:00:00Z"))
        val s3 = Session("race", "Carrera", "Carrera", Instant.parse("2026-03-22T04:00:00Z"))

        val grouped = CalendarDateUtils.groupSessionsByDate(listOf(s1, s2, s3))
        assertEquals(2, grouped.keys.size)
    }

    @Test
    fun getSessionStatus_pastSession_returnsCompleted() {
        val pastSession = Session(
            id = "fp1",
            name = "FP1",
            shortName = "FP1",
            startTime = Instant.now().minusSeconds(100000)
        )
        val status = CalendarDateUtils.getSessionStatus(pastSession)
        assertEquals(CalendarDateUtils.SessionStatus.COMPLETED, status)
    }
}
