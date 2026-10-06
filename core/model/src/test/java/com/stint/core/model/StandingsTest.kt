package com.stint.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StandingsTest {

    @Test
    fun driverStanding_defaultValues_areCorrect() {
        val standing = DriverStanding(
            position = 1,
            positionText = "1",
            points = 25f,
            wins = 1,
            driverId = "russell",
            permanentNumber = "63",
            code = "RUS",
            givenName = "George",
            familyName = "Russell",
            nationality = "British",
            constructorId = "mercedes",
            constructorName = "Mercedes"
        )

        assertEquals("George Russell", standing.fullName)
        assertEquals(0, standing.poles)
        assertNull(standing.headshotUrl)
    }

    @Test
    fun driverStanding_customPolesAndHeadshot_arePreserved() {
        val standing = DriverStanding(
            position = 1,
            positionText = "1",
            points = 25f,
            wins = 1,
            driverId = "russell",
            permanentNumber = "63",
            code = "RUS",
            givenName = "George",
            familyName = "Russell",
            nationality = "British",
            constructorId = "mercedes",
            constructorName = "Mercedes",
            poles = 3,
            headshotUrl = "https://media.formula1.com/headshots/russell.png"
        )

        assertEquals(3, standing.poles)
        assertEquals("https://media.formula1.com/headshots/russell.png", standing.headshotUrl)
    }

    @Test
    fun constructorStanding_defaultPoles_isZero() {
        val standing = ConstructorStanding(
            position = 1,
            positionText = "1",
            points = 44f,
            wins = 2,
            constructorId = "mercedes",
            name = "Mercedes",
            nationality = "German"
        )

        assertEquals(0, standing.poles)
        assertNull(standing.logoUrl)
    }

    @Test
    fun constructorStanding_customPolesAndLogo_arePreserved() {
        val standing = ConstructorStanding(
            position = 1,
            positionText = "1",
            points = 44f,
            wins = 2,
            constructorId = "mercedes",
            name = "Mercedes",
            nationality = "German",
            poles = 5,
            logoUrl = "https://example.com/mercedes_logo.png"
        )

        assertEquals(5, standing.poles)
        assertEquals("https://example.com/mercedes_logo.png", standing.logoUrl)
    }

    @Test
    fun driverStanding_copy_allowsUpdatingPolesAndHeadshot() {
        val base = DriverStanding(
            position = 1,
            positionText = "1",
            points = 25f,
            wins = 1,
            driverId = "russell",
            permanentNumber = "63",
            code = "RUS",
            givenName = "George",
            familyName = "Russell",
            nationality = "British",
            constructorId = "mercedes",
            constructorName = "Mercedes"
        )

        val updated = base.copy(poles = 2, headshotUrl = "https://example.com/russell.png")
        assertEquals(2, updated.poles)
        assertEquals("https://example.com/russell.png", updated.headshotUrl)
        assertEquals(base.fullName, updated.fullName)
    }

    @Test
    fun constructorStanding_copy_allowsUpdatingPolesAndLogo() {
        val base = ConstructorStanding(
            position = 1,
            positionText = "1",
            points = 44f,
            wins = 2,
            constructorId = "mercedes",
            name = "Mercedes",
            nationality = "German"
        )

        val updated = base.copy(poles = 7, logoUrl = "https://example.com/logo.png")
        assertEquals(7, updated.poles)
        assertEquals("https://example.com/logo.png", updated.logoUrl)
        assertEquals(base.name, updated.name)
    }
}
