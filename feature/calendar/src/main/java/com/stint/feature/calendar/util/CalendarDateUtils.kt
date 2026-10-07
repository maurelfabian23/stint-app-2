package com.stint.feature.calendar.util

import com.stint.core.model.GrandPrix
import com.stint.core.model.Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CalendarDateUtils {

    private val SPANISH_MONTHS = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    private val SPANISH_MONTH_SHORT = listOf(
        "ENE", "FEB", "MAR", "ABR", "MAY", "JUN",
        "JUL", "AGO", "SEP", "OCT", "NOV", "DIC"
    )

    fun getMonthName(yearMonth: YearMonth): String {
        val index = yearMonth.monthValue - 1
        return SPANISH_MONTHS.getOrElse(index) { yearMonth.month.name }
    }

    fun getShortMonthName(yearMonth: YearMonth): String {
        val index = yearMonth.monthValue - 1
        return SPANISH_MONTH_SHORT.getOrElse(index) { yearMonth.month.name.take(3) }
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
     * Formats the weekend date range in Spanish, e.g. "20 - 22 MAR" or "29 MAR - 01 ABR"
     */
    fun formatGrandPrixDateRange(gp: GrandPrix): String {
        return try {
            val raceDate = LocalDate.parse(gp.raceDate)
            val firstSessionDate = gp.sessions.firstOrNull()?.startTime?.let {
                it.atZone(ZoneId.systemDefault()).toLocalDate()
            } ?: raceDate.minusDays(2)

            val startDay = firstSessionDate.dayOfMonth
            val endDay = raceDate.dayOfMonth
            val monthStr = getShortMonthName(YearMonth.from(raceDate))

            if (firstSessionDate.monthValue == raceDate.monthValue) {
                "$startDay - $endDay $monthStr"
            } else {
                val startMonthStr = getShortMonthName(YearMonth.from(firstSessionDate))
                "$startDay $startMonthStr - $endDay $monthStr"
            }
        } catch (e: Exception) {
            gp.raceDate
        }
    }

    /**
     * Formats a local date in Spanish, e.g. "Viernes 20 de Marzo"
     */
    fun formatFullDate(date: LocalDate): String {
        val dayName = when (date.dayOfWeek.value) {
            1 -> "Lunes"
            2 -> "Martes"
            3 -> "Miércoles"
            4 -> "Jueves"
            5 -> "Viernes"
            6 -> "Sábado"
            7 -> "Domingo"
            else -> ""
        }
        val monthName = getMonthName(YearMonth.from(date))
        return "$dayName ${date.dayOfMonth} de $monthName"
    }

    /**
     * Formats a short day label, e.g. "VIE 20"
     */
    fun formatShortDay(date: LocalDate): String {
        val dayAbbr = when (date.dayOfWeek.value) {
            1 -> "LUN"
            2 -> "MAR"
            3 -> "MIÉ"
            4 -> "JUE"
            5 -> "VIE"
            6 -> "SÁB"
            7 -> "DOM"
            else -> ""
        }
        return "$dayAbbr ${date.dayOfMonth}"
    }

    /**
     * Formats session time converted to the user's device local timezone.
     * e.g. "12:30" or "12:30 - 13:30"
     */
    fun formatLocalTime(instant: Instant?, durationHours: Long = 1): String {
        if (instant == null) return "Horario TBD"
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
    fun groupSessionsByDate(sessions: List<Session>): Map<LocalDate, List<Session>> {
        val result = mutableMapOf<LocalDate, MutableList<Session>>()
        for (session in sessions) {
            val date = session.startTime?.let {
                it.atZone(ZoneId.systemDefault()).toLocalDate()
            } ?: continue
            result.getOrPut(date) { mutableListOf() }.add(session)
        }
        return result.toSortedMap()
    }
}
