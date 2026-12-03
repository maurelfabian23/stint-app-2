package com.stint.core.designsystem.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.stint.core.designsystem.R

/**
 * The constructors on the 2024 - 2026 grid, with their brand colour and crest.
 *
 * Constructor identifiers reach the app in many spellings (Jolpica ids such as `red_bull`, full
 * names such as "Red Bull Racing", Firestore labels, legacy names like `alphatauri`). [from] is
 * the ONE place that normalises them, so colours and logos can never disagree about a team.
 */
enum class TeamId(val color: Color, @DrawableRes val logo: Int) {
    FERRARI(TeamColors.Ferrari, R.drawable.ic_team_ferrari),
    MERCEDES(TeamColors.Mercedes, R.drawable.ic_team_mercedes),
    RED_BULL(TeamColors.RedBull, R.drawable.ic_team_red_bull),
    MCLAREN(TeamColors.McLaren, R.drawable.ic_team_mclaren),
    ASTON_MARTIN(TeamColors.AstonMartin, R.drawable.ic_team_aston_martin),
    ALPINE(TeamColors.Alpine, R.drawable.ic_team_alpine),
    WILLIAMS(TeamColors.Williams, R.drawable.ic_team_williams),
    SAUBER(TeamColors.KickSauber, R.drawable.ic_team_sauber),
    HAAS(TeamColors.Haas, R.drawable.ic_team_haas),
    RB(TeamColors.RB, R.drawable.ic_team_rb),
    AUDI(TeamColors.Audi, R.drawable.ic_team_audi),
    CADILLAC(TeamColors.Cadillac, R.drawable.ic_team_cadillac);

    companion object {
        /** Whole-string spellings that a substring rule could not tell apart (e.g. the bare "rb"). */
        private val exactAliases: Map<String, TeamId> = mapOf(
            // Jolpica id of Alfa Romeo (2023), the Sauber team.
            "alfa" to SAUBER,
            "rb" to RB,
            "rb f1 team" to RB,
            "kick" to SAUBER,
            "stake" to SAUBER
        )

        /** Resolves any known spelling of a constructor, or `null` when it is not recognised. */
        fun from(raw: String?): TeamId? {
            val id = raw?.lowercase()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            exactAliases[id]?.let { return it }
            return when {
                id.contains("ferrari") -> FERRARI
                id.contains("mercedes") || id.contains("merdeces") -> MERCEDES
                id.contains("red bull") || id.contains("red_bull") || id.contains("redbull") -> RED_BULL
                id.contains("mclaren") -> MCLAREN
                id.contains("aston") -> ASTON_MARTIN
                id.contains("alpine") -> ALPINE
                id.contains("williams") -> WILLIAMS
                id.contains("sauber") || id.contains("kick") || id.contains("stake") ||
                    id.contains("alfa romeo") || id.contains("alfa_romeo") -> SAUBER
                id.contains("haas") -> HAAS
                id.contains("audi") -> AUDI
                id.contains("cadillac") -> CADILLAC
                id.contains("racing bulls") || id.contains("racing_bulls") || id.contains("alphatauri") ||
                    id.contains("vcarb") || id.contains("visa") || id.contains("cash app") -> RB
                else -> null
            }
        }
    }
}
