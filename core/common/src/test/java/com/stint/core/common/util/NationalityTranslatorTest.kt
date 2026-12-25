package com.stint.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NationalityTranslatorTest {

    @Test
    fun toSpanish_knownNationalities_translatedCorrectly() {
        assertEquals("Italiano", NationalityTranslator.toSpanish("Italian"))
        assertEquals("Británico", NationalityTranslator.toSpanish("British"))
        assertEquals("Monegasco", NationalityTranslator.toSpanish("Monegasque"))
        assertEquals("Español", NationalityTranslator.toSpanish("Spanish"))
        assertEquals("Neerlandés", NationalityTranslator.toSpanish("Dutch"))
        assertEquals("Alemán", NationalityTranslator.toSpanish("German"))
        assertEquals("Mexicano", NationalityTranslator.toSpanish("Mexican"))
        assertEquals("Australiano", NationalityTranslator.toSpanish("Australian"))
        assertEquals("Francés", NationalityTranslator.toSpanish("French"))
        assertEquals("Canadiense", NationalityTranslator.toSpanish("Canadian"))
        assertEquals("Japonés", NationalityTranslator.toSpanish("Japanese"))
        assertEquals("Chino", NationalityTranslator.toSpanish("Chinese"))
        assertEquals("Danés", NationalityTranslator.toSpanish("Danish"))
        assertEquals("Finlandés", NationalityTranslator.toSpanish("Finnish"))
        assertEquals("Tailandés", NationalityTranslator.toSpanish("Thai"))
        assertEquals("Estadounidense", NationalityTranslator.toSpanish("American"))
        assertEquals("Argentino", NationalityTranslator.toSpanish("Argentine"))
        assertEquals("Neozelandés", NationalityTranslator.toSpanish("New Zealander"))
        assertEquals("Austriaco", NationalityTranslator.toSpanish("Austrian"))
        assertEquals("Suizo", NationalityTranslator.toSpanish("Swiss"))
        assertEquals("Brasileño", NationalityTranslator.toSpanish("Brazilian"))
    }

    @Test
    fun toSpanish_caseInsensitiveAndWhitespace_translatedCorrectly() {
        assertEquals("Italiano", NationalityTranslator.toSpanish(" italian "))
        assertEquals("Británico", NationalityTranslator.toSpanish("BRITISH"))
    }

    @Test
    fun toSpanish_nullOrBlank_returnsEmptyString() {
        assertEquals("", NationalityTranslator.toSpanish(null))
        assertEquals("", NationalityTranslator.toSpanish(""))
        assertEquals("", NationalityTranslator.toSpanish("   "))
    }

    @Test
    fun toSpanish_unknownNationality_returnsOriginalString() {
        assertEquals("Martian", NationalityTranslator.toSpanish("Martian"))
    }

    @Test
    fun localize_spanishLocale_translatesToSpanish() {
        assertEquals("Británico", NationalityTranslator.localize("British", Locale("es", "ES")))
        assertEquals("Italiano", NationalityTranslator.localize("Italian", Locale("es")))
    }

    @Test
    fun localize_nonSpanishLocale_keepsEnglish() {
        assertEquals("British", NationalityTranslator.localize(" British ", Locale.ENGLISH))
        assertEquals("Dutch", NationalityTranslator.localize("Dutch", Locale.US))
    }

    @Test
    fun localize_nullOrBlank_returnsEmptyString() {
        assertEquals("", NationalityTranslator.localize(null, Locale.ENGLISH))
        assertEquals("", NationalityTranslator.localize("  ", Locale("es")))
    }
}
