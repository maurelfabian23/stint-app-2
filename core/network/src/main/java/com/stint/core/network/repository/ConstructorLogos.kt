package com.stint.core.network.repository

/**
 * Registry of official constructor and team crest/logo URLs hosted on the Formula 1 CDN.
 * Used to populate [com.stint.core.model.ConstructorStanding.logoUrl].
 */
object ConstructorLogos {

    private val OFFICIAL_LOGOS: Map<String, String> = mapOf(
        "ferrari" to "https://media.formula1.com/content/dam/fom-website/teams/2024/ferrari-logo.png.transform/2col/image.png",
        "red_bull" to "https://media.formula1.com/content/dam/fom-website/teams/2024/red-bull-racing-logo.png.transform/2col/image.png",
        "redbull" to "https://media.formula1.com/content/dam/fom-website/teams/2024/red-bull-racing-logo.png.transform/2col/image.png",
        "mercedes" to "https://media.formula1.com/content/dam/fom-website/teams/2024/mercedes-logo.png.transform/2col/image.png",
        "mclaren" to "https://media.formula1.com/content/dam/fom-website/teams/2024/mclaren-logo.png.transform/2col/image.png",
        "aston_martin" to "https://media.formula1.com/content/dam/fom-website/teams/2024/aston-martin-logo.png.transform/2col/image.png",
        "astonmartin" to "https://media.formula1.com/content/dam/fom-website/teams/2024/aston-martin-logo.png.transform/2col/image.png",
        "alpine" to "https://media.formula1.com/content/dam/fom-website/teams/2024/alpine-logo.png.transform/2col/image.png",
        "williams" to "https://media.formula1.com/content/dam/fom-website/teams/2024/williams-logo.png.transform/2col/image.png",
        "sauber" to "https://media.formula1.com/content/dam/fom-website/teams/2024/kick-sauber-logo.png.transform/2col/image.png",
        "kick_sauber" to "https://media.formula1.com/content/dam/fom-website/teams/2024/kick-sauber-logo.png.transform/2col/image.png",
        "kick" to "https://media.formula1.com/content/dam/fom-website/teams/2024/kick-sauber-logo.png.transform/2col/image.png",
        "haas" to "https://media.formula1.com/content/dam/fom-website/teams/2024/haas-f1-team-logo.png.transform/2col/image.png",
        "haas_f1_team" to "https://media.formula1.com/content/dam/fom-website/teams/2024/haas-f1-team-logo.png.transform/2col/image.png",
        "rb" to "https://media.formula1.com/content/dam/fom-website/teams/2024/rb-logo.png.transform/2col/image.png",
        "racing_bulls" to "https://media.formula1.com/content/dam/fom-website/teams/2024/rb-logo.png.transform/2col/image.png",
        "vcarb" to "https://media.formula1.com/content/dam/fom-website/teams/2024/rb-logo.png.transform/2col/image.png"
    )

    /**
     * Resolves constructor logo URL. Returns null to prioritize the clean,
     * transparent vector drawables defined in [com.stint.core.designsystem.theme.TeamLogos],
     * which prevent white square background artifacts from external CDN tiles.
     */
    fun getLogoUrl(constructorId: String?): String? = null
}
