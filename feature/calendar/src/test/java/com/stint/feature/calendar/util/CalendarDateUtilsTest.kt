package com.stint.feature.calendar.util

import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class CalendarDateUtilsTest {

    private val spanish = Locale.forLanguageTag("es-ES")
    private val english = Locale.US
    private lateinit var previousDefault: Locale

    // Month/day names follow the device language: pin it so the Spanish expectations are deterministic.
    @Before
    fun setSpanishAsDefault() {
        previousDefault = Locale.getDefault()
        Locale.setDefault(spanish)
    }

    @After
    fun restoreDefaultLocale() = Locale.setDefault(previousDefault)

    @Test
    fun monthAndDayNames_followTheRequestedLocale() {
        assertEquals("March", CalendarDateUtils.getMonthName(YearMonth.of(2026, 3), english))
        assertEquals("Marzo", CalendarDateUtils.getMonthName(YearMonth.of(2026, 3), spanish))
        assertEquals("MAR", CalendarDateUtils.getShortMonthName(YearMonth.of(2026, 3), english))
        assertEquals("APR", CalendarDateUtils.getShortMonthName(YearMonth.of(2026, 4), english))
        val friday = LocalDate.of(2026, 3, 20)
        assertEquals("Viernes 20 de Marzo", CalendarDateUtils.formatFullDate(friday, spanish))
        assertEquals("Friday, March 20", CalendarDateUtils.formatFullDate(friday, english))
        assertEquals("VIE 20", CalendarDateUtils.formatShortDay(friday, spanish))
        assertEquals("FRI 20", CalendarDateUtils.formatShortDay(friday, english))
    }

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

        val grouped = CalendarDateUtils.groupSessionsByDate(listOf(s1, s2, s3), java.time.ZoneOffset.UTC)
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

    @Test
    fun getGrandPrixDates_crossMonth_returnsDatesInBothMonths() {
        val mexicoGp = GrandPrix(
            season = "2026",
            round = "20",
            raceName = "Mexico City GP",
            circuitId = "rodriguez",
            circuitName = "Autódromo Hermanos Rodríguez",
            locality = "Mexico City",
            country = "Mexico",
            raceDate = "2026-11-01",
            raceTime = "20:00:00Z",
            raceInstant = Instant.parse("2026-11-01T20:00:00Z"),
            sessions = listOf(
                Session("fp1", "Práctica 1", "FP1", Instant.parse("2026-10-30T18:30:00Z")),
                Session("fp2", "Práctica 2", "FP2", Instant.parse("2026-10-30T22:00:00Z")),
                Session("fp3", "Práctica 3", "FP3", Instant.parse("2026-10-31T17:30:00Z")),
                Session("qualifying", "Clasificación", "Q", Instant.parse("2026-10-31T21:00:00Z")),
                Session("race", "Carrera", "Carrera", Instant.parse("2026-11-01T20:00:00Z"))
            )
        )

        val dates = CalendarDateUtils.getGrandPrixDates(mexicoGp)
        assertTrue(dates.contains(LocalDate.of(2026, 10, 30)))
        assertTrue(dates.contains(LocalDate.of(2026, 10, 31)))
        assertTrue(dates.contains(LocalDate.of(2026, 11, 1)))

        val months = CalendarDateUtils.getGrandPrixYearMonths(mexicoGp)
        assertEquals(setOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)), months)

        assertTrue(CalendarDateUtils.isGrandPrixInMonth(mexicoGp, YearMonth.of(2026, 10)))
        assertTrue(CalendarDateUtils.isGrandPrixInMonth(mexicoGp, YearMonth.of(2026, 11)))
        org.junit.Assert.assertFalse(CalendarDateUtils.isGrandPrixInMonth(mexicoGp, YearMonth.of(2026, 9)))
    }

    @Test
    fun getGrandPrixDates_emptySessions_fallbackGeneratesWeekendDates() {
        val gpWithoutSessions = GrandPrix(
            season = "2026",
            round = "20",
            raceName = "Mexico City GP",
            circuitId = "rodriguez",
            circuitName = "Autódromo Hermanos Rodríguez",
            locality = "Mexico City",
            country = "Mexico",
            raceDate = "2026-11-01",
            raceTime = "20:00:00Z",
            raceInstant = Instant.parse("2026-11-01T20:00:00Z"),
            sessions = emptyList()
        )

        val dates = CalendarDateUtils.getGrandPrixDates(gpWithoutSessions)
        assertEquals(3, dates.size)
        assertTrue(dates.contains(LocalDate.of(2026, 10, 30)))
        assertTrue(dates.contains(LocalDate.of(2026, 10, 31)))
        assertTrue(dates.contains(LocalDate.of(2026, 11, 1)))

        val months = CalendarDateUtils.getGrandPrixYearMonths(gpWithoutSessions)
        assertEquals(setOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)), months)
    }

    @Test
    fun formatGrandPrixDateRange_crossMonth_formatsBothMonths() {
        val mexicoGp = GrandPrix(
            season = "2026",
            round = "20",
            raceName = "Mexico City GP",
            circuitId = "rodriguez",
            circuitName = "Autódromo Hermanos Rodríguez",
            locality = "Mexico City",
            country = "Mexico",
            raceDate = "2026-11-01",
            raceTime = "20:00:00Z",
            raceInstant = Instant.parse("2026-11-01T20:00:00Z"),
            sessions = emptyList()
        )

        val formattedRange = CalendarDateUtils.formatGrandPrixDateRange(mexicoGp)
        assertTrue(formattedRange.contains("OCT"))
        assertTrue(formattedRange.contains("NOV"))
        assertTrue(formattedRange.contains("30"))
        assertTrue(formattedRange.contains("1"))
    }
}
