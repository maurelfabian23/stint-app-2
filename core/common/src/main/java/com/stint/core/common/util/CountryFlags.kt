package com.stint.core.common.util

/** Flag emoji of the country hosting a Grand Prix; a chequered flag when unknown. */
fun countryFlagEmoji(country: String?): String {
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
