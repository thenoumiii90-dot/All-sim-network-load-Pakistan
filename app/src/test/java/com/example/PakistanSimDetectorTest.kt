package com.example

import com.example.model.PakistanSimDetector
import com.example.model.SimNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PakistanSimDetectorTest {
    @Test
    fun detectsAllFivePakistaniNetworks() {
        assertEquals(SimNetwork.JAZZ, PakistanSimDetector.detectNetwork("0300-1234567"))
        assertEquals(SimNetwork.JAZZ, PakistanSimDetector.detectNetwork("03211234567"))
        assertEquals(SimNetwork.ZONG, PakistanSimDetector.detectNetwork("+92 312 1234567"))
        assertEquals(SimNetwork.UFONE, PakistanSimDetector.detectNetwork("03331234567"))
        assertEquals(SimNetwork.TELENOR, PakistanSimDetector.detectNetwork("03451234567"))
        assertEquals(SimNetwork.SCOM, PakistanSimDetector.detectNetwork("03551234567"))
        assertNull(PakistanSimDetector.detectNetwork("03991234567"))
    }

    @Test
    fun normalizesAndValidatesMsisdn() {
        assertEquals("03001234567", PakistanSimDetector.normalizePhone("+92 300 1234567"))
        assertTrue(PakistanSimDetector.isValidPakistaniMobile("03558123456"))
        assertFalse(PakistanSimDetector.isValidPakistaniMobile("0300123"))
    }
}
