package com.stint.core.common.time

import java.time.Instant
import java.time.OffsetDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object TimeUtils {

    fun parseUtcInstant(dateStr: String?, timeStr: String?): Instant? {
        if (dateStr.isNullOrBlank()) return null
        return try {
            val date = LocalDate.parse(dateStr.trim())
            val time = if (!timeStr.isNullOrBlank()) {
                val cleanTime = timeStr.trim().removeSuffix("Z")
                LocalTime.parse(cleanTime)
            } else {
                LocalTime.MIDNIGHT
            }
            ZonedDateTime.of(date, time, ZoneOffset.UTC).toInstant()
        } catch (e: Exception) {
            null
        }
    }

    fun parseIsoInstant(isoStr: String?): Instant? {
        if (isoStr.isNullOrBlank()) return null
        val text = isoStr.trim()
        return try {
            Instant.parse(text)
        } catch (e: Exception) {
            // OpenF1 sends UTC offsets ("2025-04-12T16:00:00+00:00"); Instant.parse only accepts them
            // on newer runtimes, so fall back to an offset-aware parser (also valid on Android API 26+).
            try {
                OffsetDateTime.parse(text).toInstant()
            } catch (e2: Exception) {
                null
            }
        }
    }

    fun formatCountdown(remainingMillis: Long): CountdownDisplayData {
        if (remainingMillis <= 0L) {
            return CountdownDisplayData(0, 0, 0, 0, isFinished = true)
        }
        val totalSeconds = remainingMillis / 1000
        val seconds = (totalSeconds % 60).toInt()
        val totalMinutes = totalSeconds / 60
        val minutes = (totalMinutes % 60).toInt()
        val totalHours = totalMinutes / 60
        val hours = (totalHours % 24).toInt()
        val days = (totalHours / 24).toInt()

        return CountdownDisplayData(
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            isFinished = false
        )
    }

    fun formatTime(instant: Instant, zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        return try {
            val zdt = instant.atZone(zoneId)
            zdt.format(DateTimeFormatter.ofPattern("HH:mm"))
        } catch (e: Exception) {
            ""
        }
    }
}

data class CountdownDisplayData(
    val days: Int,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val isFinished: Boolean
) {
    val formattedDays: String get() = String.format("%02d", days)
    val formattedHours: String get() = String.format("%02d", hours)
    val formattedMinutes: String get() = String.format("%02d", minutes)
    val formattedSeconds: String get() = String.format("%02d", seconds)
}
