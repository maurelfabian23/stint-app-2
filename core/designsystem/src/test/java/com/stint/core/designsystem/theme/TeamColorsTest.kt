package com.stint.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class TeamColorsTest {

    @Test
    fun forConstructor_audi_returnsAudiColor() {
        assertEquals(TeamColors.Audi, TeamColors.forConstructor("audi"))
        assertEquals(TeamColors.Audi, TeamColors.forConstructor("  AUDI "))
    }

    @Test
    fun forConstructor_cadillac_returnsCadillacColor() {
        assertEquals(TeamColors.Cadillac, TeamColors.forConstructor("cadillac"))
        assertEquals(TeamColors.Cadillac, TeamColors.forConstructor("CADILLAC"))
    }

    @Test
    fun forConstructor_establishedTeams_returnCorrectColors() {
        assertEquals(TeamColors.Ferrari, TeamColors.forConstructor("ferrari"))
        assertEquals(TeamColors.Mercedes, TeamColors.forConstructor("mercedes"))
        assertEquals(TeamColors.RedBull, TeamColors.forConstructor("red_bull"))
        assertEquals(TeamColors.RedBull, TeamColors.forConstructor("redbull"))
        assertEquals(TeamColors.McLaren, TeamColors.forConstructor("mclaren"))
        assertEquals(TeamColors.AstonMartin, TeamColors.forConstructor("aston_martin"))
        assertEquals(TeamColors.AstonMartin, TeamColors.forConstructor("astonmartin"))
        assertEquals(TeamColors.Alpine, TeamColors.forConstructor("alpine"))
        assertEquals(TeamColors.Williams, TeamColors.forConstructor("williams"))
        assertEquals(TeamColors.KickSauber, TeamColors.forConstructor("sauber"))
        assertEquals(TeamColors.KickSauber, TeamColors.forConstructor("kick"))
        assertEquals(TeamColors.Haas, TeamColors.forConstructor("haas"))
        assertEquals(TeamColors.Haas, TeamColors.forConstructor("haas_f1_team"))
        assertEquals(TeamColors.RB, TeamColors.forConstructor("racing_bulls"))
    }

    @Test
    fun forConstructor_fullTeamNames_returnCorrectColors() {
        assertEquals(TeamColors.Audi, TeamColors.forConstructor("Audi F1 Team"))
        assertEquals(TeamColors.Cadillac, TeamColors.forConstructor("Cadillac F1 Team"))
        assertEquals(TeamColors.RedBull, TeamColors.forConstructor("Red Bull Racing"))
        assertEquals(TeamColors.Haas, TeamColors.forConstructor("Haas F1 Team"))
        assertEquals(TeamColors.Alpine, TeamColors.forConstructor("Alpine F1 Team"))
        assertEquals(TeamColors.Williams, TeamColors.forConstructor("Williams Racing"))
        assertEquals(TeamColors.AstonMartin, TeamColors.forConstructor("Aston Martin"))
        assertEquals(TeamColors.AstonMartin, TeamColors.forConstructor("Aston Martin F1 Team"))
        assertEquals(TeamColors.KickSauber, TeamColors.forConstructor("Stake F1 Team Kick Sauber"))
        assertEquals(TeamColors.RB, TeamColors.forConstructor("RB F1 Team"))
        assertEquals(TeamColors.RB, TeamColors.forConstructor("VCARB"))
    }

    @Test
    fun forConstructor_unknownOrNull_returnsFallbackF1Red() {
        assertEquals(F1Red, TeamColors.forConstructor(null))
        assertEquals(F1Red, TeamColors.forConstructor(""))
        assertEquals(F1Red, TeamColors.forConstructor("unknown_team"))
    }
}
