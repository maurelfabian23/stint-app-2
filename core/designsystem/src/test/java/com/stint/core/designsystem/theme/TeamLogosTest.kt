package com.stint.core.designsystem.theme

import com.stint.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Test

class TeamLogosTest {

    @Test
    fun forConstructor_ferrari_returnsFerrariLogo() {
        assertEquals(R.drawable.ic_team_ferrari, TeamLogos.forConstructor("ferrari"))
        assertEquals(R.drawable.ic_team_ferrari, TeamLogos.forConstructor("Scuderia Ferrari"))
    }

    @Test
    fun forConstructor_mercedes_returnsMercedesLogo() {
        assertEquals(R.drawable.ic_team_mercedes, TeamLogos.forConstructor("mercedes"))
        assertEquals(R.drawable.ic_team_mercedes, TeamLogos.forConstructor("Mercedes-AMG Petronas F1 Team"))
    }

    @Test
    fun forConstructor_redBull_returnsRedBullLogo() {
        assertEquals(R.drawable.ic_team_red_bull, TeamLogos.forConstructor("red_bull"))
        assertEquals(R.drawable.ic_team_red_bull, TeamLogos.forConstructor("redbull"))
        assertEquals(R.drawable.ic_team_red_bull, TeamLogos.forConstructor("Red Bull Racing"))
    }

    @Test
    fun forConstructor_mclaren_returnsMcLarenLogo() {
        assertEquals(R.drawable.ic_team_mclaren, TeamLogos.forConstructor("mclaren"))
        assertEquals(R.drawable.ic_team_mclaren, TeamLogos.forConstructor("McLaren F1 Team"))
    }

    @Test
    fun forConstructor_astonMartin_returnsAstonMartinLogo() {
        assertEquals(R.drawable.ic_team_aston_martin, TeamLogos.forConstructor("aston_martin"))
        assertEquals(R.drawable.ic_team_aston_martin, TeamLogos.forConstructor("Aston Martin"))
    }

    @Test
    fun forConstructor_alpine_returnsAlpineLogo() {
        assertEquals(R.drawable.ic_team_alpine, TeamLogos.forConstructor("alpine"))
        assertEquals(R.drawable.ic_team_alpine, TeamLogos.forConstructor("Alpine F1 Team"))
    }

    @Test
    fun forConstructor_williams_returnsWilliamsLogo() {
        assertEquals(R.drawable.ic_team_williams, TeamLogos.forConstructor("williams"))
        assertEquals(R.drawable.ic_team_williams, TeamLogos.forConstructor("Williams Racing"))
    }

    @Test
    fun forConstructor_sauber_returnsSauberLogo() {
        assertEquals(R.drawable.ic_team_sauber, TeamLogos.forConstructor("sauber"))
        assertEquals(R.drawable.ic_team_sauber, TeamLogos.forConstructor("kick_sauber"))
        assertEquals(R.drawable.ic_team_sauber, TeamLogos.forConstructor("Stake F1 Team Kick Sauber"))
    }

    @Test
    fun forConstructor_haas_returnsHaasLogo() {
        assertEquals(R.drawable.ic_team_haas, TeamLogos.forConstructor("haas"))
        assertEquals(R.drawable.ic_team_haas, TeamLogos.forConstructor("Haas F1 Team"))
    }

    @Test
    fun forConstructor_racingBulls_returnsRBLogo() {
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("rb"))
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("racing_bulls"))
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("RB F1 Team"))
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("vcarb"))
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("rb visa"))
        assertEquals(R.drawable.ic_team_rb, TeamLogos.forConstructor("visa cash app rb"))
    }

    @Test
    fun forConstructor_audi_returnsAudiLogo() {
        assertEquals(R.drawable.ic_team_audi, TeamLogos.forConstructor("audi"))
        assertEquals(R.drawable.ic_team_audi, TeamLogos.forConstructor("Audi F1 Team"))
    }

    @Test
    fun forConstructor_cadillac_returnsCadillacLogo() {
        assertEquals(R.drawable.ic_team_cadillac, TeamLogos.forConstructor("cadillac"))
        assertEquals(R.drawable.ic_team_cadillac, TeamLogos.forConstructor("Cadillac F1 Team"))
    }

    @Test
    fun forConstructor_nullOrUnknown_returnsDefaultLogo() {
        assertEquals(R.drawable.ic_team_default, TeamLogos.forConstructor(null))
        assertEquals(R.drawable.ic_team_default, TeamLogos.forConstructor(""))
        assertEquals(R.drawable.ic_team_default, TeamLogos.forConstructor("some_fantasy_team"))
    }
}
