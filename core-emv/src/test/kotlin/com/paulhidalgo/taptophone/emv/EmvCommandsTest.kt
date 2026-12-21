package com.paulhidalgo.taptophone.emv

import org.junit.Assert.assertEquals
import org.junit.Test

class EmvCommandsTest {

    @Test
    fun buildsStandardSelectPpseCommand() {
        val cmd = EmvCommands.selectPpse()
        assertEquals(
            "00 A4 04 00 0E 32 50 41 59 2E 53 59 53 2E 44 44 46 30 31 00",
            cmd.toHex(spaced = true)
        )
    }

    @Test
    fun buildsSelectAidCommand() {
        val cmd = EmvCommands.selectAid("A0000000031010", "VISA")
        assertEquals(
            "00 A4 04 00 07 A0 00 00 00 03 10 10 00",
            cmd.toHex(spaced = true)
        )
    }

    @Test
    fun buildsEmptyPdolGpoCommand() {
        val cmd = EmvCommands.getProcessingOptionsEmptyPdol()
        assertEquals("80 A8 00 00 02 83 00 00", cmd.toHex(spaced = true))
    }

    @Test
    fun mapsAidsToCardSchemes() {
        assertEquals(CardScheme.VISA, CardScheme.fromAid("A0000000031010"))
        assertEquals(CardScheme.MASTERCARD, CardScheme.fromAid("A0000000041010"))
        assertEquals(CardScheme.AMEX, CardScheme.fromAid("A00000002501"))
        assertEquals(CardScheme.UNKNOWN, CardScheme.fromAid("D2760000850101"))
    }
}
