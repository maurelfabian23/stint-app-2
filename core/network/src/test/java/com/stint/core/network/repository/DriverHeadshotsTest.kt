package com.stint.core.network.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverHeadshotsTest {

    @Test
    fun getHeadshotUrl_arvidLindblad_returnsValidPortraitUrl() {
        val byId = DriverHeadshots.getHeadshotUrl(driverId = "arvid_lindblad")
        val byNumber = DriverHeadshots.getHeadshotUrl(permanentNumber = "41")
        val byCode = DriverHeadshots.getHeadshotUrl(code = "LIN")
        val byFamily = DriverHeadshots.getHeadshotUrl(familyName = "Lindblad")

        assertNotNull(byId)
        assertTrue(byId!!.contains("lindblad", ignoreCase = true))
        assertFalse(DriverHeadshots.isBrokenHeadshotUrl(byId))

        org.junit.Assert.assertEquals(byId, byNumber)
        org.junit.Assert.assertEquals(byId, byCode)
        org.junit.Assert.assertEquals(byId, byFamily)
    }

    @Test
    fun getHeadshotUrl_tsunoda_returnsValidUrl() {
        val byId = DriverHeadshots.getHeadshotUrl(driverId = "tsunoda")
        val byNumber = DriverHeadshots.getHeadshotUrl(permanentNumber = "22")
        val byCode = DriverHeadshots.getHeadshotUrl(code = "TSU")

        assertNotNull(byId)
        assertTrue(byId!!.contains("YUKTSU01"))
        assertFalse(DriverHeadshots.isBrokenHeadshotUrl(byId))

        org.junit.Assert.assertEquals(byId, byNumber)
        org.junit.Assert.assertEquals(byId, byCode)
    }

    @Test
    fun getHeadshotUrl_doohan_returnsValidUrl() {
        val byId = DriverHeadshots.getHeadshotUrl(driverId = "doohan")
        val byNumber = DriverHeadshots.getHeadshotUrl(permanentNumber = "7")
        val byCode = DriverHeadshots.getHeadshotUrl(code = "DOO")

        assertNotNull(byId)
        assertTrue(byId!!.contains("JACDOO01"))
        assertFalse(DriverHeadshots.isBrokenHeadshotUrl(byId))

        org.junit.Assert.assertEquals(byId, byNumber)
        org.junit.Assert.assertEquals(byId, byCode)
    }

    @Test
    fun isBrokenHeadshotUrl_detectsKnownBrokenPatterns() {
        assertTrue(DriverHeadshots.isBrokenHeadshotUrl(null))
        assertTrue(DriverHeadshots.isBrokenHeadshotUrl(""))
        assertTrue(DriverHeadshots.isBrokenHeadshotUrl("   "))
        assertTrue(DriverHeadshots.isBrokenHeadshotUrl("https://media.formula1.com/.../ARVLIN01_Arvid_Lindblad/arvlin01.png..."))
        assertFalse(DriverHeadshots.isBrokenHeadshotUrl("https://media.formula1.com/.../YUKTSU01_Yuki_Tsunoda/yuktsu01.png..."))
        assertFalse(DriverHeadshots.isBrokenHeadshotUrl("https://upload.wikimedia.org/.../Arvid_Lindblad.jpg"))
    }

    @Test
    fun getHeadshotUrl_unknown_returnsNull() {
        assertNull(DriverHeadshots.getHeadshotUrl(driverId = "unknown_driver_id"))
        assertNull(DriverHeadshots.getHeadshotUrl(null, null, null, null))
    }
}
