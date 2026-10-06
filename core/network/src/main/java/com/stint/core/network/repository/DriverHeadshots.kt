package com.stint.core.network.repository

/**
 * Registry of official driver portrait headshot URLs for the Formula 1 championship.
 * Serves as fallback and override for drivers missing from OpenF1 sessions or having broken CDN references.
 */
object DriverHeadshots {

    // Verified high-resolution portrait for Arvid Lindblad (Red Bull / Racing Bulls athlete CDN)
    // Directly accessible by Android OkHttp/Coil (HTTP 200 OK) without user-agent restrictions
    private const val LINDBLAD_HEADSHOT =
        "https://img.redbull.com/images/c_crop,x_2298,y_0,h_5352,w_3211/c_fill,w_486,h_810/q_auto,f_auto/redbullcom/2026/3/26/edwxecx3ltqzxpmxrkcn/arvid-lindblad-race-suit-qualifying-china-f1"

    private const val TSUNODA_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/Y/YUKTSU01_Yuki_Tsunoda/yuktsu01.png.transform/1col/image.png"

    private const val DOOHAN_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/J/JACDOO01_Jack_Doohan/jacdoo01.png.transform/1col/image.png"

    private const val ZHOU_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GUAZHO01_Guanyu_Zhou/guazho01.png.transform/1col/image.png"

    private const val MAGNUSSEN_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/K/KEVMAG01_Kevin_Magnussen/kevmag01.png.transform/1col/image.png"

    private const val RICCIARDO_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/D/DANRIC01_Daniel_Ricciardo/danric01.png.transform/1col/image.png"

    private const val SARGEANT_HEADSHOT =
        "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LOGSAR01_Logan_Sargeant/logsar01.png.transform/1col/image.png"

    private val FALLBACK_HEADSHOTS: Map<String, String> = mapOf(
        // Arvid Lindblad (#41, LIN)
        "arvid_lindblad" to LINDBLAD_HEADSHOT,
        "lindblad" to LINDBLAD_HEADSHOT,
        "41" to LINDBLAD_HEADSHOT,
        "lin" to LINDBLAD_HEADSHOT,

        // Yuki Tsunoda (#22, TSU)
        "tsunoda" to TSUNODA_HEADSHOT,
        "yuki_tsunoda" to TSUNODA_HEADSHOT,
        "22" to TSUNODA_HEADSHOT,
        "tsu" to TSUNODA_HEADSHOT,

        // Jack Doohan (#7, DOO)
        "doohan" to DOOHAN_HEADSHOT,
        "jack_doohan" to DOOHAN_HEADSHOT,
        "7" to DOOHAN_HEADSHOT,
        "doo" to DOOHAN_HEADSHOT,

        // Andrea Kimi Antonelli (#12, ANT)
        "antonelli" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/K/ANDANT01_Kimi_Antonelli/andant01.png.transform/1col/image.png",
        "12" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/K/ANDANT01_Kimi_Antonelli/andant01.png.transform/1col/image.png",
        "ant" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/K/ANDANT01_Kimi_Antonelli/andant01.png.transform/1col/image.png",

        // George Russell (#63, RUS)
        "russell" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GEORUS01_George_Russell/georus01.png.transform/1col/image.png",
        "63" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GEORUS01_George_Russell/georus01.png.transform/1col/image.png",
        "rus" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GEORUS01_George_Russell/georus01.png.transform/1col/image.png",

        // Lewis Hamilton (#44, HAM)
        "hamilton" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LEWHAM01_Lewis_Hamilton/lewham01.png.transform/1col/image.png",
        "44" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LEWHAM01_Lewis_Hamilton/lewham01.png.transform/1col/image.png",
        "ham" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LEWHAM01_Lewis_Hamilton/lewham01.png.transform/1col/image.png",

        // Charles Leclerc (#16, LEC)
        "leclerc" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CHALEC01_Charles_Leclerc/chalec01.png.transform/1col/image.png",
        "16" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CHALEC01_Charles_Leclerc/chalec01.png.transform/1col/image.png",
        "lec" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CHALEC01_Charles_Leclerc/chalec01.png.transform/1col/image.png",

        // Lando Norris (#1 or #4, NOR)
        "norris" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANNOR01_Lando_Norris/lannor01.png.transform/1col/image.png",
        "1" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANNOR01_Lando_Norris/lannor01.png.transform/1col/image.png",
        "4" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANNOR01_Lando_Norris/lannor01.png.transform/1col/image.png",
        "nor" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANNOR01_Lando_Norris/lannor01.png.transform/1col/image.png",

        // Max Verstappen (#3 or #1, VER)
        "max_verstappen" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/M/MAXVER01_Max_Verstappen/maxver01.png.transform/1col/image.png",
        "verstappen" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/M/MAXVER01_Max_Verstappen/maxver01.png.transform/1col/image.png",
        "3" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/M/MAXVER01_Max_Verstappen/maxver01.png.transform/1col/image.png",
        "ver" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/M/MAXVER01_Max_Verstappen/maxver01.png.transform/1col/image.png",

        // Oscar Piastri (#81, PIA)
        "piastri" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OSCPIA01_Oscar_Piastri/oscpia01.png.transform/1col/image.png",
        "81" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OSCPIA01_Oscar_Piastri/oscpia01.png.transform/1col/image.png",
        "pia" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OSCPIA01_Oscar_Piastri/oscpia01.png.transform/1col/image.png",

        // Isack Hadjar (#6, HAD)
        "hadjar" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/I/ISAHAD01_Isack_Hadjar/isahad01.png.transform/1col/image.png",
        "6" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/I/ISAHAD01_Isack_Hadjar/isahad01.png.transform/1col/image.png",
        "had" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/I/ISAHAD01_Isack_Hadjar/isahad01.png.transform/1col/image.png",

        // Liam Lawson (#30, LAW)
        "lawson" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LIALAW01_Liam_Lawson/lialaw01.png.transform/1col/image.png",
        "30" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LIALAW01_Liam_Lawson/lialaw01.png.transform/1col/image.png",
        "law" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LIALAW01_Liam_Lawson/lialaw01.png.transform/1col/image.png",

        // Pierre Gasly (#10, GAS)
        "gasly" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/P/PIEGAS01_Pierre_Gasly/piegas01.png.transform/1col/image.png",
        "10" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/P/PIEGAS01_Pierre_Gasly/piegas01.png.transform/1col/image.png",
        "gas" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/P/PIEGAS01_Pierre_Gasly/piegas01.png.transform/1col/image.png",

        // Franco Colapinto (#43, COL)
        "colapinto" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FRACOL01_Franco_Colapinto/fracol01.png.transform/1col/image.png",
        "43" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FRACOL01_Franco_Colapinto/fracol01.png.transform/1col/image.png",
        "col" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FRACOL01_Franco_Colapinto/fracol01.png.transform/1col/image.png",

        // Oliver Bearman (#87, BEA)
        "bearman" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OLIBEA01_Oliver_Bearman/olibea01.png.transform/1col/image.png",
        "87" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OLIBEA01_Oliver_Bearman/olibea01.png.transform/1col/image.png",
        "bea" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/O/OLIBEA01_Oliver_Bearman/olibea01.png.transform/1col/image.png",

        // Gabriel Bortoleto (#5, BOR)
        "bortoleto" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GABBOR01_Gabriel_Bortoleto/gabbor01.png.transform/1col/image.png",
        "5" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GABBOR01_Gabriel_Bortoleto/gabbor01.png.transform/1col/image.png",
        "bor" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/G/GABBOR01_Gabriel_Bortoleto/gabbor01.png.transform/1col/image.png",

        // Nico Hülkenberg (#27, HUL)
        "hulkenberg" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/N/NICHUL01_Nico_Hulkenberg/nichul01.png.transform/1col/image.png",
        "27" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/N/NICHUL01_Nico_Hulkenberg/nichul01.png.transform/1col/image.png",
        "hul" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/N/NICHUL01_Nico_Hulkenberg/nichul01.png.transform/1col/image.png",

        // Esteban Ocon (#31, OCO)
        "ocon" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/E/ESTOCO01_Esteban_Ocon/estoco01.png.transform/1col/image.png",
        "31" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/E/ESTOCO01_Esteban_Ocon/estoco01.png.transform/1col/image.png",
        "oco" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/E/ESTOCO01_Esteban_Ocon/estoco01.png.transform/1col/image.png",

        // Fernando Alonso (#14, ALO)
        "alonso" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FERALO01_Fernando_Alonso/feralo01.png.transform/1col/image.png",
        "14" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FERALO01_Fernando_Alonso/feralo01.png.transform/1col/image.png",
        "alo" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/F/FERALO01_Fernando_Alonso/feralo01.png.transform/1col/image.png",

        // Carlos Sainz (#55, SAI)
        "sainz" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CARSAI01_Carlos_Sainz/carsai01.png.transform/1col/image.png",
        "55" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CARSAI01_Carlos_Sainz/carsai01.png.transform/1col/image.png",
        "sai" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/C/CARSAI01_Carlos_Sainz/carsai01.png.transform/1col/image.png",

        // Alexander Albon (#23, ALB)
        "albon" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/A/ALEALB01_Alexander_Albon/alealb01.png.transform/1col/image.png",
        "23" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/A/ALEALB01_Alexander_Albon/alealb01.png.transform/1col/image.png",
        "alb" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/A/ALEALB01_Alexander_Albon/alealb01.png.transform/1col/image.png",

        // Lance Stroll (#18, STR)
        "stroll" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANSTR01_Lance_Stroll/lanstr01.png.transform/1col/image.png",
        "18" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANSTR01_Lance_Stroll/lanstr01.png.transform/1col/image.png",
        "str" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/L/LANSTR01_Lance_Stroll/lanstr01.png.transform/1col/image.png",

        // Valtteri Bottas (#77, BOT)
        "bottas" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/V/VALBOT01_Valtteri_Bottas/valbot01.png.transform/1col/image.png",
        "77" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/V/VALBOT01_Valtteri_Bottas/valbot01.png.transform/1col/image.png",
        "bot" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/V/VALBOT01_Valtteri_Bottas/valbot01.png.transform/1col/image.png",

        // Sergio Pérez (#11, PER)
        "perez" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/S/SERPER01_Sergio_Perez/serper01.png.transform/1col/image.png",
        "11" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/S/SERPER01_Sergio_Perez/serper01.png.transform/1col/image.png",
        "per" to "https://media.formula1.com/d_driver_fallback_image.png/content/dam/fom-website/drivers/S/SERPER01_Sergio_Perez/serper01.png.transform/1col/image.png",

        // Guanyu Zhou (#24, ZHO)
        "zhou" to ZHOU_HEADSHOT,
        "guanyu_zhou" to ZHOU_HEADSHOT,
        "24" to ZHOU_HEADSHOT,
        "zho" to ZHOU_HEADSHOT,

        // Kevin Magnussen (#20, MAG)
        "magnussen" to MAGNUSSEN_HEADSHOT,
        "kevin_magnussen" to MAGNUSSEN_HEADSHOT,
        "20" to MAGNUSSEN_HEADSHOT,
        "mag" to MAGNUSSEN_HEADSHOT,

        // Daniel Ricciardo (#3, RIC)
        "ricciardo" to RICCIARDO_HEADSHOT,
        "daniel_ricciardo" to RICCIARDO_HEADSHOT,
        "ric" to RICCIARDO_HEADSHOT,

        // Logan Sargeant (#2, SAR)
        "sargeant" to SARGEANT_HEADSHOT,
        "logan_sargeant" to SARGEANT_HEADSHOT,
        "2" to SARGEANT_HEADSHOT,
        "sar" to SARGEANT_HEADSHOT
    )

    /**
     * Checks if a URL from OpenF1 or third-party is a known broken or 404 image link.
     */
    fun isBrokenHeadshotUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        // OpenF1 serves a broken 404 link on F1 CDN for Arvid Lindblad
        if (url.contains("ARVLIN01", ignoreCase = true)) return true
        return false
    }

    /**
     * Finds a verified official headshot URL for the given driver keys.
     */
    fun getHeadshotUrl(
        driverId: String? = null,
        permanentNumber: String? = null,
        code: String? = null,
        familyName: String? = null
    ): String? {
        val keys = listOfNotNull(
            driverId?.lowercase()?.trim(),
            permanentNumber?.trim(),
            code?.lowercase()?.trim(),
            familyName?.lowercase()?.trim()
        )
        for (key in keys) {
            if (key.isNotEmpty()) {
                val hit = FALLBACK_HEADSHOTS[key]
                if (hit != null) return hit
            }
        }
        return null
    }
}
