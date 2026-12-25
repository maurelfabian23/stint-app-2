package com.stint.core.common.util

import java.util.Locale

/**
 * Utility to localize driver and constructor nationalities/demonyms
 * returned in English by the Jolpica/Ergast API.
 */
object NationalityTranslator {

    private val NATIONALITY_MAP: Map<String, String> = mapOf(
        "italian" to "Italiano",
        "british" to "Británico",
        "monegasque" to "Monegasco",
        "spanish" to "Español",
        "dutch" to "Neerlandés",
        "german" to "Alemán",
        "mexican" to "Mexicano",
        "australian" to "Australiano",
        "french" to "Francés",
        "canadian" to "Canadiense",
        "japanese" to "Japonés",
        "chinese" to "Chino",
        "danish" to "Danés",
        "finnish" to "Finlandés",
        "thai" to "Tailandés",
        "american" to "Estadounidense",
        "argentine" to "Argentino",
        "argentinian" to "Argentino",
        "new zealander" to "Neozelandés",
        "austrian" to "Austriaco",
        "swiss" to "Suizo",
        "brazilian" to "Brasileño",
        "polish" to "Polaco",
        "swedish" to "Sueco",
        "belgian" to "Belga",
        "irish" to "Irlandés",
        "south african" to "Sudafricano",
        "portuguese" to "Portugués",
        "russian" to "Ruso",
        "colombian" to "Colombiano",
        "venezuelan" to "Venezolano",
        "indian" to "Indio",
        "indonesian" to "Indonesio",
        "malaysian" to "Malasio"
    )

    /**
     * Translates an English demonym or nationality string to Spanish.
     * If no translation is found, returns the trimmed original string.
     */
    fun toSpanish(nationality: String?): String {
        if (nationality.isNullOrBlank()) return ""
        val normalized = nationality.trim().lowercase()
        return NATIONALITY_MAP[normalized] ?: nationality.trim()
    }

    /**
     * Localizes an English demonym/nationality for [locale]: translates to Spanish when the
     * locale language is Spanish, otherwise returns the trimmed English value.
     */
    fun localize(nationality: String?, locale: Locale = Locale.getDefault()): String {
        if (nationality.isNullOrBlank()) return ""
        return if (locale.language.equals("es", ignoreCase = true)) {
            toSpanish(nationality)
        } else {
            nationality.trim()
        }
    }
}
