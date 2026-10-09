package com.stint.feature.livetiming.component.circuit

/**
 * Normalized 2D coordinate on an F1 circuit path.
 */
data class TrackPoint(
    val x: Float,
    val y: Float,
    val sector: Int,
    val isDrs: Boolean = false,
    val isStartFinish: Boolean = false
)

/**
 * Official 2D layout and metadata for a Formula 1 circuit.
 */
data class CircuitLayout(
    val circuitId: String,
    val name: String,
    val country: String,
    val isClockwise: Boolean,
    val totalLaps: Int,
    val trackPoints: List<TrackPoint>,
    val pitLanePoints: List<TrackPoint> = emptyList()
)

object CircuitLayoutRegistry {

    /**
     * Marina Bay Street Circuit (Singapore Grand Prix)
     * 62 laps, anti-clockwise, street circuit through Marina Bay.
     */
    val MarinaBay: CircuitLayout = CircuitLayout(
        circuitId = "marina_bay",
        name = "Marina Bay Street Circuit",
        country = "Singapur",
        isClockwise = false,
        totalLaps = 62,
        trackPoints = listOf(
            // --- Sector 1: Start/Finish straight (Republic Blvd) to Turn 5 ---
            TrackPoint(0.24f, 0.88f, sector = 3, isDrs = true),
            TrackPoint(0.32f, 0.88f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.40f, 0.88f, sector = 1, isDrs = true),
            TrackPoint(0.48f, 0.88f, sector = 1, isDrs = false), // Braking T1
            TrackPoint(0.54f, 0.86f, sector = 1, isDrs = false), // Turn 1 left
            TrackPoint(0.57f, 0.80f, sector = 1, isDrs = false), // Turn 2 right
            TrackPoint(0.54f, 0.74f, sector = 1, isDrs = false), // Turn 3 left
            TrackPoint(0.60f, 0.69f, sector = 1, isDrs = false), // Turn 4
            TrackPoint(0.68f, 0.68f, sector = 1, isDrs = true),  // Turn 5 exit to DRS straight
            TrackPoint(0.76f, 0.67f, sector = 1, isDrs = true),  // Raffles Blvd DRS run
            TrackPoint(0.84f, 0.65f, sector = 1, isDrs = true),
            TrackPoint(0.90f, 0.60f, sector = 1, isDrs = false), // Turn 6 kink

            // --- Sector 2: Turn 7 Memorial, Padang, Anderson Bridge & Esplanade ---
            TrackPoint(0.92f, 0.52f, sector = 2, isDrs = false), // Turn 7 heavy braking
            TrackPoint(0.88f, 0.44f, sector = 2, isDrs = false), // Turn 7 apex (left)
            TrackPoint(0.82f, 0.40f, sector = 2, isDrs = false), // Turn 8 right onto Stamford Rd
            TrackPoint(0.75f, 0.38f, sector = 2, isDrs = false), // Turn 9 left onto St Andrew's Rd
            TrackPoint(0.68f, 0.35f, sector = 2, isDrs = true),  // Padang straight
            TrackPoint(0.60f, 0.32f, sector = 2, isDrs = true),
            TrackPoint(0.52f, 0.30f, sector = 2, isDrs = false), // Turn 10 kink
            TrackPoint(0.44f, 0.28f, sector = 2, isDrs = false), // Approaching Anderson Bridge
            TrackPoint(0.38f, 0.25f, sector = 2, isDrs = false), // Turn 11 & 12 chicane
            TrackPoint(0.32f, 0.23f, sector = 2, isDrs = false), // Anderson Bridge crossing
            TrackPoint(0.26f, 0.25f, sector = 2, isDrs = false), // Turn 13 hairpin entry
            TrackPoint(0.22f, 0.31f, sector = 2, isDrs = false), // Turn 13 apex (tight right)
            TrackPoint(0.24f, 0.39f, sector = 2, isDrs = true),  // Esplanade Drive DRS straight
            TrackPoint(0.28f, 0.47f, sector = 2, isDrs = true),
            TrackPoint(0.32f, 0.55f, sector = 2, isDrs = true),
            TrackPoint(0.35f, 0.62f, sector = 2, isDrs = false), // Turn 14 braking

            // --- Sector 3: Raffles Ave, New bypass straight & Final Corners ---
            TrackPoint(0.32f, 0.68f, sector = 3, isDrs = false), // Turn 14 right
            TrackPoint(0.26f, 0.70f, sector = 3, isDrs = false), // Turn 15 left
            TrackPoint(0.20f, 0.73f, sector = 3, isDrs = true),  // New 2023+ bypass DRS run
            TrackPoint(0.15f, 0.76f, sector = 3, isDrs = true),
            TrackPoint(0.12f, 0.80f, sector = 3, isDrs = false), // Turn 16 chicane entry
            TrackPoint(0.12f, 0.85f, sector = 3, isDrs = false), // Turn 17 chicane exit
            TrackPoint(0.15f, 0.88f, sector = 3, isDrs = false), // Turn 18 penultimate turn
            TrackPoint(0.19f, 0.88f, sector = 3, isDrs = true)   // Turn 19 final left onto main straight
        ),
        pitLanePoints = listOf(
            TrackPoint(0.24f, 0.92f, sector = 3),
            TrackPoint(0.36f, 0.92f, sector = 1),
            TrackPoint(0.46f, 0.92f, sector = 1)
        )
    )

    /**
     * Autodromo Nazionale Monza (Italian Grand Prix)
     * 53 laps, clockwise, Temple of Speed.
     */
    val Monza: CircuitLayout = CircuitLayout(
        circuitId = "monza",
        name = "Autodromo Nazionale Monza",
        country = "Italia",
        isClockwise = true,
        totalLaps = 53,
        trackPoints = listOf(
            // Sector 1: Rettifilo straight to Curva Grande
            TrackPoint(0.20f, 0.82f, sector = 3, isDrs = true),
            TrackPoint(0.32f, 0.82f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.50f, 0.82f, sector = 1, isDrs = true),
            TrackPoint(0.68f, 0.82f, sector = 1, isDrs = false), // Prima Variante T1-T2
            TrackPoint(0.72f, 0.76f, sector = 1, isDrs = false),
            TrackPoint(0.70f, 0.68f, sector = 1, isDrs = false),
            TrackPoint(0.72f, 0.58f, sector = 1, isDrs = false), // Curva Grande (Curva Biassono)
            TrackPoint(0.76f, 0.48f, sector = 1, isDrs = false),

            // Sector 2: Variante della Roggia, Lesmo 1 & 2 to Serraglio
            TrackPoint(0.79f, 0.38f, sector = 2, isDrs = true),
            TrackPoint(0.80f, 0.30f, sector = 2, isDrs = false), // Variante Roggia T4-T5
            TrackPoint(0.76f, 0.24f, sector = 2, isDrs = false),
            TrackPoint(0.78f, 0.18f, sector = 2, isDrs = false), // Curva di Lesmo 1
            TrackPoint(0.84f, 0.16f, sector = 2, isDrs = false),
            TrackPoint(0.88f, 0.22f, sector = 2, isDrs = false), // Curva di Lesmo 2
            TrackPoint(0.85f, 0.32f, sector = 2, isDrs = true),  // Serraglio straight
            TrackPoint(0.78f, 0.44f, sector = 2, isDrs = true),

            // Sector 3: Variante Ascari & Curva Parabolica (Alboreto)
            TrackPoint(0.66f, 0.48f, sector = 3, isDrs = false), // Variante Ascari T8-T10
            TrackPoint(0.54f, 0.50f, sector = 3, isDrs = false),
            TrackPoint(0.42f, 0.52f, sector = 3, isDrs = true),  // Rettifilo verso Parabolica
            TrackPoint(0.30f, 0.54f, sector = 3, isDrs = true),
            TrackPoint(0.18f, 0.58f, sector = 3, isDrs = false), // Curva Parabolica entry
            TrackPoint(0.12f, 0.68f, sector = 3, isDrs = false), // Parabolica apex
            TrackPoint(0.14f, 0.78f, sector = 3, isDrs = true)   // Parabolica exit
        ),
        pitLanePoints = listOf(
            TrackPoint(0.20f, 0.86f, sector = 3),
            TrackPoint(0.36f, 0.86f, sector = 1),
            TrackPoint(0.52f, 0.86f, sector = 1)
        )
    )

    /**
     * Circuit de Spa-Francorchamps (Belgian Grand Prix)
     * 44 laps, clockwise, Ardennes rollercoaster.
     */
    val Spa: CircuitLayout = CircuitLayout(
        circuitId = "spa",
        name = "Circuit de Spa-Francorchamps",
        country = "Bélgica",
        isClockwise = true,
        totalLaps = 44,
        trackPoints = listOf(
            // Sector 1: Start/Finish, La Source, Eau Rouge, Raidillon, Kemmel Straight
            TrackPoint(0.26f, 0.78f, sector = 3, isDrs = true),
            TrackPoint(0.34f, 0.78f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.42f, 0.78f, sector = 1, isDrs = false), // La Source hairpin
            TrackPoint(0.45f, 0.84f, sector = 1, isDrs = false),
            TrackPoint(0.40f, 0.88f, sector = 1, isDrs = false),
            TrackPoint(0.36f, 0.82f, sector = 1, isDrs = false), // Eau Rouge & Raidillon
            TrackPoint(0.40f, 0.68f, sector = 1, isDrs = true),  // Kemmel Straight
            TrackPoint(0.48f, 0.52f, sector = 1, isDrs = true),
            TrackPoint(0.56f, 0.36f, sector = 1, isDrs = true),

            // Sector 2: Les Combes, Bruxelles, Speaker's Corner, Pouhon
            TrackPoint(0.62f, 0.28f, sector = 2, isDrs = false), // Les Combes chicane
            TrackPoint(0.70f, 0.26f, sector = 2, isDrs = false),
            TrackPoint(0.76f, 0.32f, sector = 2, isDrs = false), // Bruxelles hairpin
            TrackPoint(0.78f, 0.42f, sector = 2, isDrs = false),
            TrackPoint(0.84f, 0.48f, sector = 2, isDrs = false),
            TrackPoint(0.90f, 0.56f, sector = 2, isDrs = false), // Pouhon double left
            TrackPoint(0.86f, 0.66f, sector = 2, isDrs = false),
            TrackPoint(0.78f, 0.72f, sector = 2, isDrs = false),

            // Sector 3: Campus, Stavelot, Blanchimont, Bus Stop chicane
            TrackPoint(0.70f, 0.74f, sector = 3, isDrs = false), // Stavelot
            TrackPoint(0.58f, 0.76f, sector = 3, isDrs = true),  // Blanchimont
            TrackPoint(0.44f, 0.75f, sector = 3, isDrs = true),
            TrackPoint(0.32f, 0.74f, sector = 3, isDrs = false), // Bus Stop chicane
            TrackPoint(0.28f, 0.75f, sector = 3, isDrs = true)
        ),
        pitLanePoints = listOf(
            TrackPoint(0.26f, 0.82f, sector = 3),
            TrackPoint(0.36f, 0.82f, sector = 1)
        )
    )

    /**
     * Silverstone Circuit (British Grand Prix)
     * 52 laps, clockwise, high-speed flowing circuit.
     */
    val Silverstone: CircuitLayout = CircuitLayout(
        circuitId = "silverstone",
        name = "Silverstone Circuit",
        country = "Reino Unido",
        isClockwise = true,
        totalLaps = 52,
        trackPoints = listOf(
            // Sector 1: Hamilton Straight, Abbey, Farm, Village, The Loop, Aintree, Wellington
            TrackPoint(0.38f, 0.82f, sector = 3, isDrs = true),
            TrackPoint(0.48f, 0.82f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.58f, 0.82f, sector = 1, isDrs = false), // Abbey T1
            TrackPoint(0.66f, 0.78f, sector = 1, isDrs = false), // Farm curve
            TrackPoint(0.72f, 0.72f, sector = 1, isDrs = false), // Village T3
            TrackPoint(0.68f, 0.65f, sector = 1, isDrs = false), // The Loop T4 hairpin
            TrackPoint(0.62f, 0.68f, sector = 1, isDrs = false), // Aintree
            TrackPoint(0.54f, 0.66f, sector = 1, isDrs = true),  // Wellington Straight
            TrackPoint(0.42f, 0.62f, sector = 1, isDrs = true),

            // Sector 2: Brooklands, Luffield, Woodcote, Copse, Maggotts-Becketts
            TrackPoint(0.34f, 0.58f, sector = 2, isDrs = false), // Brooklands
            TrackPoint(0.32f, 0.50f, sector = 2, isDrs = false), // Luffield hairpin
            TrackPoint(0.38f, 0.44f, sector = 2, isDrs = false), // Woodcote
            TrackPoint(0.48f, 0.40f, sector = 2, isDrs = false), // Copse corner
            TrackPoint(0.58f, 0.34f, sector = 2, isDrs = false), // Maggotts
            TrackPoint(0.66f, 0.28f, sector = 2, isDrs = false), // Becketts
            TrackPoint(0.72f, 0.24f, sector = 2, isDrs = false), // Chapel exit

            // Sector 3: Hangar Straight, Stowe, Vale, Club
            TrackPoint(0.78f, 0.32f, sector = 3, isDrs = true),  // Hangar Straight
            TrackPoint(0.82f, 0.46f, sector = 3, isDrs = true),
            TrackPoint(0.85f, 0.60f, sector = 3, isDrs = false), // Stowe corner
            TrackPoint(0.78f, 0.72f, sector = 3, isDrs = false), // Vale
            TrackPoint(0.70f, 0.80f, sector = 3, isDrs = false), // Club corner
            TrackPoint(0.56f, 0.82f, sector = 3, isDrs = true)
        )
    )

    /**
     * Circuit de Monaco (Monaco Grand Prix)
     * 78 laps, clockwise, ultimate street circuit.
     */
    val Monaco: CircuitLayout = CircuitLayout(
        circuitId = "monaco",
        name = "Circuit de Monaco",
        country = "Mónaco",
        isClockwise = true,
        totalLaps = 78,
        trackPoints = listOf(
            // Sector 1: Sainte-Dévote, Beau Rivage, Massenet, Casino
            TrackPoint(0.35f, 0.82f, sector = 3, isDrs = true),
            TrackPoint(0.45f, 0.82f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.56f, 0.80f, sector = 1, isDrs = false), // Sainte-Dévote
            TrackPoint(0.64f, 0.70f, sector = 1, isDrs = false), // Beau Rivage climb
            TrackPoint(0.72f, 0.58f, sector = 1, isDrs = false), // Massenet
            TrackPoint(0.76f, 0.48f, sector = 1, isDrs = false), // Casino Square

            // Sector 2: Mirabeau, Fairmont Hairpin, Portier, Tunnel
            TrackPoint(0.74f, 0.38f, sector = 2, isDrs = false), // Mirabeau Haute
            TrackPoint(0.68f, 0.30f, sector = 2, isDrs = false), // Fairmont Hairpin
            TrackPoint(0.60f, 0.28f, sector = 2, isDrs = false), // Mirabeau Bas
            TrackPoint(0.54f, 0.32f, sector = 2, isDrs = false), // Portier
            TrackPoint(0.52f, 0.42f, sector = 2, isDrs = false), // Tunnel
            TrackPoint(0.48f, 0.52f, sector = 2, isDrs = false), // Nouvelle Chicane

            // Sector 3: Tabac, Piscine, La Rascasse, Anthony Noghès
            TrackPoint(0.44f, 0.60f, sector = 3, isDrs = false), // Tabac
            TrackPoint(0.38f, 0.66f, sector = 3, isDrs = false), // Piscine (Swimming Pool)
            TrackPoint(0.32f, 0.72f, sector = 3, isDrs = false), // La Rascasse
            TrackPoint(0.28f, 0.78f, sector = 3, isDrs = false), // Anthony Noghès
            TrackPoint(0.32f, 0.82f, sector = 3, isDrs = true)
        )
    )

    /**
     * Default fallback circuit with flowing, realistic geometry and sectors.
     */
    val DefaultLayout: CircuitLayout = CircuitLayout(
        circuitId = "default",
        name = "Circuito Internacional",
        country = "Fórmula 1",
        isClockwise = true,
        totalLaps = 57,
        trackPoints = listOf(
            TrackPoint(0.32f, 0.84f, sector = 3, isDrs = true),
            TrackPoint(0.40f, 0.84f, sector = 1, isDrs = true, isStartFinish = true),
            TrackPoint(0.56f, 0.84f, sector = 1, isDrs = true),
            TrackPoint(0.72f, 0.84f, sector = 1, isDrs = true),
            TrackPoint(0.84f, 0.80f, sector = 1, isDrs = false),
            TrackPoint(0.87f, 0.67f, sector = 1, isDrs = false),
            TrackPoint(0.82f, 0.52f, sector = 1, isDrs = true),
            TrackPoint(0.73f, 0.36f, sector = 1, isDrs = true),
            TrackPoint(0.50f, 0.12f, sector = 1, isDrs = false),
            TrackPoint(0.38f, 0.17f, sector = 2, isDrs = true),
            TrackPoint(0.32f, 0.37f, sector = 2, isDrs = true),
            TrackPoint(0.38f, 0.55f, sector = 2, isDrs = false),
            TrackPoint(0.43f, 0.66f, sector = 2, isDrs = false),
            TrackPoint(0.28f, 0.69f, sector = 2, isDrs = false),
            TrackPoint(0.19f, 0.48f, sector = 2, isDrs = false),
            TrackPoint(0.23f, 0.33f, sector = 2, isDrs = false),
            TrackPoint(0.25f, 0.19f, sector = 3, isDrs = false),
            TrackPoint(0.11f, 0.16f, sector = 3, isDrs = false),
            TrackPoint(0.08f, 0.39f, sector = 3, isDrs = false),
            TrackPoint(0.12f, 0.68f, sector = 3, isDrs = false),
            TrackPoint(0.18f, 0.81f, sector = 3, isDrs = false),
            TrackPoint(0.28f, 0.84f, sector = 3, isDrs = true)
        )
    )

    /**
     * Resolves the official [CircuitLayout] by circuit ID or circuit name.
     */
    fun forCircuit(circuitId: String?, circuitName: String? = null): CircuitLayout {
        val id = circuitId?.lowercase()?.trim() ?: ""
        val name = circuitName?.lowercase()?.trim() ?: ""

        return when {
            id.contains("marina_bay") || id.contains("singapore") || name.contains("marina bay") || name.contains("singapur") || name.contains("singapore") -> MarinaBay
            id.contains("monza") || name.contains("monza") -> Monza
            id.contains("spa") || name.contains("spa-francorchamps") || name.contains("francorchamps") -> Spa
            id.contains("silverstone") || name.contains("silverstone") -> Silverstone
            id.contains("monaco") || name.contains("mónaco") || name.contains("monte carlo") -> Monaco
            id.contains("bahrain") || id.contains("sakhir") || name.contains("bahrain") || name.contains("sakhir") ->
                DefaultLayout.copy(circuitId = "bahrain", name = "Bahrain International Circuit", totalLaps = 57, country = "Baréin")
            id.contains("albert_park") || id.contains("melbourne") || name.contains("albert park") || name.contains("melbourne") ->
                DefaultLayout.copy(circuitId = "albert_park", name = "Albert Park Circuit", totalLaps = 58, country = "Australia")
            id.contains("red_bull_ring") || id.contains("spielberg") || name.contains("red bull ring") ->
                DefaultLayout.copy(circuitId = "red_bull_ring", name = "Red Bull Ring", totalLaps = 71, country = "Austria")
            id.contains("interlagos") || name.contains("interlagos") || name.contains("josé carlos pace") ->
                DefaultLayout.copy(circuitId = "interlagos", name = "Autódromo José Carlos Pace", isClockwise = false, totalLaps = 71, country = "Brasil")
            id.contains("rodriguez") || name.contains("hermanos rodríguez") || name.contains("mexico") ->
                DefaultLayout.copy(circuitId = "rodriguez", name = "Autódromo Hermanos Rodríguez", totalLaps = 71, country = "México")
            id.contains("americas") || id.contains("cota") || name.contains("americas") || name.contains("austin") ->
                DefaultLayout.copy(circuitId = "americas", name = "Circuit of the Americas", isClockwise = false, totalLaps = 56, country = "Estados Unidos")
            id.contains("suzuka") || name.contains("suzuka") ->
                DefaultLayout.copy(circuitId = "suzuka", name = "Suzuka International Racing Course", totalLaps = 53, country = "Japón")
            id.contains("yas_marina") || name.contains("yas marina") || name.contains("abu dhabi") ->
                DefaultLayout.copy(circuitId = "yas_marina", name = "Yas Marina Circuit", isClockwise = false, totalLaps = 58, country = "Emiratos Árabes")
            else -> DefaultLayout
        }
    }
}
