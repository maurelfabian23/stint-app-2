package com.stint.feature.calendar.util

import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object CalendarDateUtils {

    // Month/day names come from java.time for the requested locale (the device language by default):
    // no hardcoded Spanish tables.

    private fun String.capitalized(locale: Locale): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

    fun getMonthName(yearMonth: YearMonth, locale: Locale = Locale.getDefault()): String =
        yearMonth.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).capitalized(locale)

    /** Upper-case abbreviation without a trailing period, e.g. "MAR" / "SEPT". */
    fun getShortMonthName(yearMonth: YearMonth, locale: Locale = Locale.getDefault()): String =
        yearMonth.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale).trimEnd('.').uppercase(locale)

    /**
     * Returns all distinct local dates on which this Grand Prix takes place.
     * Takes into account all session start times, race date, and falls back to
     * a Friday-to-Sunday weekend span when session data is missing or incomplete.
     */
    fun getGrandPrixDates(gp: GrandPrix): Set<LocalDate> {
        val dates = mutableSetOf<LocalDate>()
        val raceLocalDate = try {
            LocalDate.parse(gp.raceDate)
        } catch (e: Exception) {
            gp.raceInstant?.atZone(ZoneId.systemDefault())?.toLocalDate()
        }

        // Add all dates from sessions with start time
        for (session in gp.sessions) {
            session.startTime?.let { instant ->
                dates.add(instant.atZone(ZoneId.systemDefault()).toLocalDate())
            }
        }

        raceLocalDate?.let { dates.add(it) }

        // Fallback: If sessions are missing or only contain 1 date (e.g. only the race),
        // ensure standard weekend span (Friday and Saturday preceding raceDate)
        if (dates.size <= 1 && raceLocalDate != null) {
            dates.add(raceLocalDate.minusDays(1))
            dates.add(raceLocalDate.minusDays(2))
        }

        return dates.toSortedSet()
    }

    /**
     * Returns all YearMonth periods that this Grand Prix spans.
     * For weekends spanning month boundaries (e.g. Mexico City GP Oct 30 - Nov 1),
     * this returns both YearMonths (e.g. [2026-10, 2026-11]).
     */
    fun getGrandPrixYearMonths(gp: GrandPrix): Set<YearMonth> {
        val dates = getGrandPrixDates(gp)
        if (dates.isEmpty()) {
            return getGrandPrixYearMonth(gp)?.let { setOf(it) } ?: emptySet()
        }
        return dates.map { YearMonth.from(it) }.toSet()
    }

    /**
     * Checks if a Grand Prix has any activity (sessions or race) in the specified month.
     */
    fun isGrandPrixInMonth(gp: GrandPrix, month: YearMonth): Boolean {
        return getGrandPrixYearMonths(gp).contains(month)
    }

    fun getGrandPrixYearMonth(gp: GrandPrix): YearMonth? {
        return try {
            val localDate = LocalDate.parse(gp.raceDate)
            YearMonth.from(localDate)
        } catch (e: Exception) {
            gp.raceInstant?.let {
                YearMonth.from(it.atZone(ZoneId.systemDefault()).toLocalDate())
            }
        }
    }

    /**
     * Formats the weekend date range in Spanish, e.g. "20 - 22 MAR" or "30 OCT - 01 NOV"
     */
    fun formatGrandPrixDateRange(gp: GrandPrix): String {
        return try {
            val dates = getGrandPrixDates(gp)
            val firstSessionDate = dates.firstOrNull() ?: LocalDate.parse(gp.raceDate).minusDays(2)
            val lastDate = dates.lastOrNull() ?: LocalDate.parse(gp.raceDate)

            val startDay = firstSessionDate.dayOfMonth
            val endDay = lastDate.dayOfMonth
            val endMonthStr = getShortMonthName(YearMonth.from(lastDate))

            if (firstSessionDate.monthValue == lastDate.monthValue) {
                "$startDay - $endDay $endMonthStr"
            } else {
                val startMonthStr = getShortMonthName(YearMonth.from(firstSessionDate))
                "$startDay $startMonthStr - $endDay $endMonthStr"
            }
        } catch (e: Exception) {
            gp.raceDate
        }
    }

    /**
     * Formats a local date for the locale, e.g. "Viernes 20 de Marzo" (es) / "Friday, March 20" (en).
     */
    fun formatFullDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).capitalized(locale)
        val monthName = getMonthName(YearMonth.from(date), locale)
        return if (locale.language == "es") {
            "$dayName ${date.dayOfMonth} de $monthName"
        } else {
            "$dayName, $monthName ${date.dayOfMonth}"
        }
    }

    /**
     * Formats a short day label, e.g. "VIE 20" (es) / "FRI 20" (en)
     */
    fun formatShortDay(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val dayAbbr = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.').uppercase(locale)
        return "$dayAbbr ${date.dayOfMonth}"
    }

    /**
     * Formats session time converted to the user's device local timezone.
     * e.g. "12:30" or "12:30 - 13:30"
     */
    fun formatLocalTime(instant: Instant?, durationHours: Long = 1): String {
        if (instant == null) return "TBD"
        val zonedDateTime = instant.atZone(ZoneId.systemDefault())
        val startTime = zonedDateTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
        val endTime = zonedDateTime.plusHours(durationHours).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
        return "$startTime - $endTime"
    }

    /**
     * Formats session time in UTC reference, e.g. "04:30 UTC"
     */
    fun formatUtcTime(instant: Instant?): String {
        if (instant == null) return "TBD"
        val zonedDateTime = instant.atZone(ZoneId.of("UTC"))
        return "${zonedDateTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))} UTC"
    }

    /**
     * Returns country flag emoji for Grand Prix locations.
     */
    fun getFlagEmoji(country: String?): String {
        val c = country?.trim()?.lowercase() ?: return "🏁"
        return when {
            c.contains("australia") -> "🇦🇺"
            c.contains("china") -> "🇨🇳"
            c.contains("japan") || c.contains("japón") -> "🇯🇵"
            c.contains("bahrain") || c.contains("baréin") -> "🇧🇭"
            c.contains("saudi") || c.contains("arabia") -> "🇸🇦"
            c.contains("usa") || c.contains("united states") || c.contains("estados unidos") || c.contains("miami") || c.contains("vegas") || c.contains("austin") -> "🇺🇸"
            c.contains("italy") || c.contains("italia") || c.contains("imola") || c.contains("monza") -> "🇮🇹"
            c.contains("monaco") || c.contains("mónaco") -> "🇲🇨"
            c.contains("spain") || c.contains("españa") -> "🇪🇸"
            c.contains("canada") || c.contains("canadá") -> "🇨🇦"
            c.contains("austria") -> "🇦🇹"
            c.contains("uk") || c.contains("britain") || c.contains("reino unido") || c.contains("silverstone") -> "🇬🇧"
            c.contains("hungary") || c.contains("hungría") -> "🇭🇺"
            c.contains("belgium") || c.contains("bélgica") || c.contains("spa") -> "🇧🇪"
            c.contains("netherlands") || c.contains("países bajos") || c.contains("holanda") || c.contains("zandvoort") -> "🇳🇱"
            c.contains("azerbaijan") || c.contains("azerbaiyán") || c.contains("baku") -> "🇦🇿"
            c.contains("singapore") || c.contains("singapur") -> "🇸🇬"
            c.contains("mexico") || c.contains("méxico") -> "🇲🇽"
            c.contains("brazil") || c.contains("brasil") -> "🇧🇷"
            c.contains("qatar") || c.contains("catar") -> "🇶🇦"
            c.contains("uae") || c.contains("emirates") || c.contains("abu dhabi") || c.contains("emiratos") -> "🇦🇪"
            else -> "🏁"
        }
    }

    enum class SessionStatus {
        COMPLETED,
        LIVE,
        UPCOMING,
        SCHEDULED
    }

    fun getSessionStatus(session: Session, now: Instant = Instant.now()): SessionStatus {
        val start = session.startTime ?: return SessionStatus.SCHEDULED
        val end = start.plus(Duration.ofHours(2))
        return when {
            now.isAfter(end) -> SessionStatus.COMPLETED
            now.isAfter(start) && now.isBefore(end) -> SessionStatus.LIVE
            now.isBefore(start) && Duration.between(now, start).toDays() < 7 -> SessionStatus.UPCOMING
            else -> SessionStatus.SCHEDULED
        }
    }

    /**
     * Groups sessions by their local date.
     */
    fun groupSessionsByDate(
        sessions: List<Session>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, List<Session>> {
        val result = mutableMapOf<LocalDate, MutableList<Session>>()
        for (session in sessions) {
            val date = session.startTime?.let {
                it.atZone(zoneId).toLocalDate()
            } ?: continue
            result.getOrPut(date) { mutableListOf() }.add(session)
        }
        return result.toSortedMap()
    }
}
