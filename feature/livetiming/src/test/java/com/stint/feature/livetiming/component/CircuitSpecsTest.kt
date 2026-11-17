package com.stint.feature.livetiming.component

import org.junit.Assert.assertEquals
import org.junit.Test

class CircuitSpecsTest {

    @Test
    fun yasMarina_resolvesToAbuDhabi_notSingapore() {
        assertEquals("5.281 km", getCircuitTechnicalSpecs("yas_marina")?.lengthKm)
    }

    @Test
    fun marinaBay_resolvesToSingapore() {
        assertEquals("4.940 km", getCircuitTechnicalSpecs("marina_bay")?.lengthKm)
    }
}
