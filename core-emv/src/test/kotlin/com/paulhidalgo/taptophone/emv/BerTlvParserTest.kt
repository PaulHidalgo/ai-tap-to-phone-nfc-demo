package com.paulhidalgo.taptophone.emv

import com.paulhidalgo.taptophone.emv.HexUtils.hexToBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BerTlvParserTest {

    @Test
    fun parsesNestedPpseTemplateWithMultiByteTags() {
        val raw = "6F23840E325041592E5359532E4444463031A511BF0C0E610C4F07A0000000031010870101".hexToBytes()
        val result = BerTlvParser.parse(raw)

        assertFalse("Expected valid BER-TLV", result.isMalformed)
        assertEquals(1, result.nodes.size)
        val fci = result.nodes.first()
        assertEquals("6F", fci.tagHex)

        val aid = fci.findFirst("4F")
        assertNotNull(aid)
        assertEquals("A0000000031010", aid?.valueHex)

        val fciIssuer = fci.findFirst("BF0C")
        assertNotNull(fciIssuer)
        assertEquals("87", fciIssuer?.findFirst("87")?.tagHex)
    }

    @Test
    fun detectsTruncatedValueWithoutThrowing() {
        val truncated = "6F208407A000".hexToBytes()
        val result = BerTlvParser.parse(truncated)

        assertTrue("Expected malformed flag for truncated TLV", result.isMalformed)
        assertNotNull(result.errorMessage)
    }

    @Test
    fun detectsTruncatedMultiByteTagWithoutThrowing() {
        val truncated = "9F".hexToBytes()
        val result = BerTlvParser.parse(truncated)

        assertTrue(result.isMalformed)
        assertNotNull(result.errorMessage)
    }

    @Test
    fun skipsPaddingBytes() {
        val padded = "00FF4F07A0000000041010FF".hexToBytes()
        val result = BerTlvParser.parse(padded)

        assertFalse(result.isMalformed)
        assertEquals(1, result.nodes.size)
        assertEquals("A0000000041010", result.nodes.first().valueHex)
    }
}
