package com.stint.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeamIdTest {

    @Test
    fun from_resolvesJolpicaIdsAndFullNamesToTheSameTeam() {
        assertEquals(TeamId.RED_BULL, TeamId.from("red_bull"))
        assertEquals(TeamId.RED_BULL, TeamId.from("Red Bull Racing"))
        assertEquals(TeamId.SAUBER, TeamId.from("Stake F1 Team Kick Sauber"))
        assertEquals(TeamId.RB, TeamId.from("rb"))
        assertEquals(TeamId.RB, TeamId.from("Visa Cash App RB F1 Team"))
        assertEquals(TeamId.RB, TeamId.from("racing_bulls"))
        assertEquals(TeamId.MERCEDES, TeamId.from("Mercedes-AMG Petronas F1 Team"))
    }

    @Test
    fun racingBulls_isNotConfusedWithRedBull() {
        assertEquals(TeamId.RB, TeamId.from("Racing Bulls"))
        assertEquals(TeamId.RED_BULL, TeamId.from("Red Bull"))
    }

    @Test
    fun from_unknownBlankOrNull_isNull() {
        assertNull(TeamId.from(null))
        assertNull(TeamId.from("  "))
        assertNull(TeamId.from("some_fantasy_team"))
    }

    @Test
    fun colorAndLogo_alwaysComeFromTheSameTeam() {
        TeamId.entries.forEach { team ->
            assertEquals(team.color, TeamColors.forConstructor(team.name))
        }
        listOf("ferrari", "Haas F1 Team", "Audi F1 Team", "cadillac").forEach { raw ->
            val team = TeamId.from(raw)!!
            assertEquals(team.color, TeamColors.forConstructor(raw))
            assertEquals(team.logo, TeamLogos.forConstructor(raw))
        }
    }
}
