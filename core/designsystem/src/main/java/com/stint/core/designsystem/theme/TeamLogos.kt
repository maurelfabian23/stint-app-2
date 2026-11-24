package com.stint.core.designsystem.theme

import androidx.annotation.DrawableRes
import com.stint.core.designsystem.R

/**
 * Official team crests, shields and logos for Formula 1 constructors (2024 - 2026 grid).
 */
object TeamLogos {

    /** Crest of a constructor (any spelling, see [TeamId.from]); a neutral placeholder when unknown. */
    @DrawableRes
    fun forConstructor(constructorId: String?): Int = TeamId.from(constructorId)?.logo ?: R.drawable.ic_team_default
}
