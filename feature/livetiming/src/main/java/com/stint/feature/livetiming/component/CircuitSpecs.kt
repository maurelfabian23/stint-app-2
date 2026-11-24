package com.stint.feature.livetiming.component

/**
 * Technical specification data for an F1 circuit.
 */
typealias CircuitTechnicalSpecs = com.stint.core.model.CircuitSpecs


fun getCircuitTechnicalSpecs(circuitId: String?): CircuitTechnicalSpecs? {
    val id = circuitId?.lowercase() ?: ""
    return when {
        id.contains("albert") || id.contains("melbourne") ->
            CircuitTechnicalSpecs("5.278 km", 14, 4, "1:19.813", "Ch. Leclerc", "2024")
        id.contains("bahrain") || id.contains("sakhir") ->
            CircuitTechnicalSpecs("5.412 km", 15, 3, "1:31.447", "P. de la Rosa", "2005")
        id.contains("jeddah") || id.contains("saudi") ->
            CircuitTechnicalSpecs("6.174 km", 27, 3, "1:30.734", "L. Hamilton", "2021")
        id.contains("suzuka") || id.contains("japan") ->
            CircuitTechnicalSpecs("5.807 km", 18, 1, "1:30.983", "L. Hamilton", "2019")
        id.contains("shanghai") || id.contains("china") ->
            CircuitTechnicalSpecs("5.451 km", 16, 2, "1:32.238", "M. Schumacher", "2004")
        id.contains("miami") ->
            CircuitTechnicalSpecs("5.412 km", 19, 3, "1:29.708", "M. Verstappen", "2023")
        id.contains("monaco") || id.contains("monte") ->
            CircuitTechnicalSpecs("3.337 km", 19, 1, "1:12.909", "L. Hamilton", "2021")
        id.contains("catalunya") || id.contains("barcelona") || id.contains("spain") ->
            CircuitTechnicalSpecs("4.657 km", 14, 2, "1:16.330", "M. Verstappen", "2023")
        id.contains("villeneuve") || id.contains("montreal") || id.contains("canada") ->
            CircuitTechnicalSpecs("4.361 km", 14, 2, "1:13.078", "V. Bottas", "2019")
        id.contains("red_bull") || id.contains("spielberg") || id.contains("austria") ->
            CircuitTechnicalSpecs("4.318 km", 10, 3, "1:05.619", "C. Sainz", "2020")
        id.contains("silverstone") || id.contains("britain") || id.contains("british") ->
            CircuitTechnicalSpecs("5.891 km", 18, 2, "1:27.097", "M. Verstappen", "2020")
        id.contains("hungaroring") || id.contains("hungary") || id.contains("budapest") ->
            CircuitTechnicalSpecs("4.381 km", 14, 2, "1:16.627", "L. Hamilton", "2020")
        id.contains("spa") || id.contains("francorchamps") || id.contains("belgium") ->
            CircuitTechnicalSpecs("7.004 km", 19, 2, "1:44.701", "S. Pérez", "2024")
        id.contains("zandvoort") || id.contains("dutch") || id.contains("netherlands") ->
            CircuitTechnicalSpecs("4.259 km", 14, 2, "1:11.097", "L. Hamilton", "2021")
        id.contains("monza") || id.contains("italy") || id.contains("italia") ->
            CircuitTechnicalSpecs("5.793 km", 11, 2, "1:21.046", "R. Barrichello", "2004")
        id.contains("baku") || id.contains("azerbaijan") ->
            CircuitTechnicalSpecs("6.003 km", 20, 2, "1:43.009", "C. Leclerc", "2019")
        // Must precede the Singapore branch: "yas_marina" also contains "marina".
        id.contains("yas_marina") || id.contains("abu_dhabi") ->
            CircuitTechnicalSpecs("5.281 km", 16, 2, "1:26.103", "M. Verstappen", "2021")
        id.contains("marina") || id.contains("singapore") ->
            CircuitTechnicalSpecs("4.940 km", 19, 4, "1:34.486", "D. Ricciardo", "2024")
        id.contains("americas") || id.contains("cota") || id.contains("austin") ->
            CircuitTechnicalSpecs("5.513 km", 20, 2, "1:36.169", "C. Leclerc", "2019")
        id.contains("rodriguez") || id.contains("mexico") ->
            CircuitTechnicalSpecs("4.304 km", 17, 3, "1:17.774", "V. Bottas", "2021")
        id.contains("interlagos") || id.contains("brazil") || id.contains("sao_paulo") ->
            CircuitTechnicalSpecs("4.309 km", 15, 2, "1:10.540", "V. Bottas", "2018")
        id.contains("vegas") || id.contains("las_vegas") ->
            CircuitTechnicalSpecs("6.201 km", 17, 2, "1:35.490", "O. Piastri", "2023")
        id.contains("losail") || id.contains("qatar") ->
            CircuitTechnicalSpecs("5.419 km", 16, 1, "1:24.319", "M. Verstappen", "2023")
        else -> null
    }
}
