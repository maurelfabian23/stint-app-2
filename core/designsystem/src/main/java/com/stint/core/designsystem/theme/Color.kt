package com.stint.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// F1 Brand Colors Oficiales
val F1Red = Color(0xFFFF1E00)
val F1RedDark = Color(0xFFCC1800)
val F1DarkAsphalt = Color(0xFF15151E)
val F1Carbon = Color(0xFF1E1F2B)
val F1SurfaceVariantDark = Color(0xFF262837)
val F1CardBorderDark = Color(0xFF32364A)
val F1GoldAccent = Color(0xFFFFB800)
val F1GreenLive = Color(0xFF00E676)

/**
 * Semantic colours shared by every screen: medals for podium positions and the
 * gain / loss / caution signals of timing tables. Use these instead of inline hex literals.
 */
object StatusColors {
    val Gold = Color(0xFFFFD700)
    val Silver = Color(0xFFC0C0C0)
    val Bronze = Color(0xFFCD7F32)
    val Positive = Color(0xFF22C55E)
    val Negative = Color(0xFFEF4444)
    val Warning = Color(0xFFF59E0B)
    val FastestLap = Color(0xFFBA68C8)
}

/** Timing sectors on circuit maps. */
object SectorColors {
    val S1 = Color(0xFF00E5FF)
    val S2 = Color(0xFFFFD600)
    val S3 = Color(0xFFE040FB)
}

/** Layers of the drawn track. */
object TrackColors {
    val Bed = Color(0xFF1E212B)
    val Surface = Color(0xFF2C2F3D)
}

// Team Colors (2024 - 2026 Grid)
object TeamColors {
    val Ferrari = Color(0xFFE80020)
    val Mercedes = Color(0xFF27F4D2)
    val RedBull = Color(0xFF3671C6)
    val McLaren = Color(0xFFFF8000)
    val AstonMartin = Color(0xFF229971)
    val Alpine = Color(0xFF0093CC)
    val Williams = Color(0xFF64C4FF)
    val KickSauber = Color(0xFF52E252)
    val Haas = Color(0xFFB6BABD)
    val RB = Color(0xFF6692FF)
    val Audi = Color(0xFFF50537)
    val Cadillac = Color(0xFF909090)

    /** Brand colour of a constructor (any spelling, see [TeamId.from]); [F1Red] when unknown. */
    fun forConstructor(constructorId: String?): Color = TeamId.from(constructorId)?.color ?: F1Red
}

// Dark High-Octane F1 Color Scheme
val StintDarkColorScheme = darkColorScheme(
    primary = F1Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5C0000),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFFFB4AB),
    onSecondary = Color(0xFF690005),
    secondaryContainer = Color(0xFF2D2E38),
    onSecondaryContainer = Color(0xFFE2E2EC),
    tertiary = F1GoldAccent,
    onTertiary = Color(0xFF432C00),
    background = F1DarkAsphalt,
    onBackground = Color(0xFFE2E2E6),
    surface = F1Carbon,
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = F1SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = F1CardBorderDark,
    outlineVariant = Color(0xFF44474F)
)

// Clean Crisp Light Color Scheme
val StintLightColorScheme = lightColorScheme(
    primary = F1Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF535F70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E3F7),
    onSecondaryContainer = Color(0xFF101C2B),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color.White,
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE4E7EE),
    onSurfaceVariant = Color(0xFF44474F),
    outline = Color(0xFFC7CAD1),
    outlineVariant = Color(0xFFE0E2EC)
)
