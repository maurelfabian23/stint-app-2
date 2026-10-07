package com.stint.core.designsystem.theme

import androidx.annotation.DrawableRes
import com.stint.core.designsystem.R

/**
 * Official team crests, shields and logos for Formula 1 constructors (2024 - 2026 grid).
 */
object TeamLogos {

    @DrawableRes
    fun forConstructor(constructorId: String?): Int {
        val id = constructorId?.lowercase()?.trim() ?: return R.drawable.ic_team_default
        return when (id) {
            "ferrari" -> R.drawable.ic_team_ferrari
            "mercedes", "merdeces", "mercedes-amg", "mercedes f1" -> R.drawable.ic_team_mercedes
            "red_bull", "redbull", "red bull", "red bull racing" -> R.drawable.ic_team_red_bull
            "mclaren", "mclaren f1 team" -> R.drawable.ic_team_mclaren
            "aston_martin", "astonmartin", "aston martin", "aston martin f1 team" -> R.drawable.ic_team_aston_martin
            "alpine", "alpine f1 team" -> R.drawable.ic_team_alpine
            "williams", "williams racing" -> R.drawable.ic_team_williams
            "sauber", "kick_sauber", "kick sauber", "kick", "stake" -> R.drawable.ic_team_sauber
            "haas", "haas_f1_team", "haas f1 team" -> R.drawable.ic_team_haas
            "rb", "alphatauri", "racing_bulls", "racing bulls", "rb f1 team", "vcarb", "rb visa", "visa cash app rb", "visa cash app" -> R.drawable.ic_team_rb
            "audi", "audi f1 team" -> R.drawable.ic_team_audi
            "cadillac", "cadillac f1 team" -> R.drawable.ic_team_cadillac
            else -> when {
                id.contains("ferrari") -> R.drawable.ic_team_ferrari
                id.contains("mercedes") || id.contains("merdeces") -> R.drawable.ic_team_mercedes
                id.contains("red bull") || id.contains("redbull") -> R.drawable.ic_team_red_bull
                id.contains("mclaren") -> R.drawable.ic_team_mclaren
                id.contains("aston") -> R.drawable.ic_team_aston_martin
                id.contains("alpine") -> R.drawable.ic_team_alpine
                id.contains("williams") -> R.drawable.ic_team_williams
                id.contains("sauber") || id.contains("kick") || id.contains("stake") -> R.drawable.ic_team_sauber
                id.contains("haas") -> R.drawable.ic_team_haas
                id.contains("audi") -> R.drawable.ic_team_audi
                id.contains("cadillac") -> R.drawable.ic_team_cadillac
                id.contains("racing bulls") || id.contains("alphatauri") || id.contains("vcarb") || id.contains("visa") || id.contains("cash app") || id == "rb" -> R.drawable.ic_team_rb
                else -> R.drawable.ic_team_default
            }
        }
    }
}
