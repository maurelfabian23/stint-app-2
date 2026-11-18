package com.stint.core.common.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TimeUtilsTest {

    @Test
    fun parseUtcInstant_validDateAndTime_returnsInstant() {
        val instant = TimeUtils.parseUtcInstant("2026-03-29", "15:00:00Z")
        assertNotNull(instant)
        assertEquals(Instant.parse("2026-03-29T15:00:00Z"), instant)
    }

    @Test
    fun parseUtcInstant_invalidDate_returnsNull() {
        val instant = TimeUtils.parseUtcInstant("invalid-date", "15:00:00")
        assertNull(instant)
    }

    @Test
    fun formatCountdown_remainingMillis_formatsCorrectly() {
        val remainingMillis = (2 * 86400 + 3 * 3600 + 4 * 60 + 5) * 1000L
        val data = TimeUtils.formatCountdown(remainingMillis)
        assertEquals(2, data.days)
        assertEquals(3, data.hours)
        assertEquals(4, data.minutes)
        assertEquals(5, data.seconds)
        assertEquals("02", data.formattedDays)
        assertEquals("03", data.formattedHours)
        assertEquals("04", data.formattedMinutes)
        assertEquals("05", data.formattedSeconds)
    }

    @Test
    fun formatTime_formatsHoursAndMinutesInUtc() {
        val instant = Instant.parse("2026-03-29T14:30:00Z")
        val formatted = TimeUtils.formatTime(instant, ZoneId.of("UTC"))
        assertEquals("14:30", formatted)
    }

    @Test
    fun parseIsoInstant_acceptsZuluAndUtcOffsets_asSentByOpenF1() {
        val expected = java.time.Instant.parse("2025-04-12T16:00:00Z")
        assertEquals(expected, TimeUtils.parseIsoInstant("2025-04-12T16:00:00Z"))
        assertEquals(expected, TimeUtils.parseIsoInstant("2025-04-12T16:00:00+00:00"))
        assertEquals(expected, TimeUtils.parseIsoInstant("  2025-04-12T18:00:00+02:00 "))
        assertEquals(
            java.time.Instant.parse("2025-04-12T16:00:00.123456Z"),
            TimeUtils.parseIsoInstant("2025-04-12T16:00:00.123456+00:00")
        )
    }

    @Test
    fun parseIsoInstant_rejectsGarbage() {
        assertNull(TimeUtils.parseIsoInstant(null))
        assertNull(TimeUtils.parseIsoInstant(""))
        assertNull(TimeUtils.parseIsoInstant("not a date"))
    }
}
