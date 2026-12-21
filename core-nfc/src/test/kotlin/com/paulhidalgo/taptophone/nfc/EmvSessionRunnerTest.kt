package com.paulhidalgo.taptophone.nfc

import com.paulhidalgo.taptophone.emv.CardScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmvSessionRunnerTest {

    private val runner = EmvSessionRunner(readSampleRecordAfterGpo = true)

    @Test
    fun runsVisaHappyPathWithValidTlv() {
        val result = runner.run(SimulatedCardTransport(SimulatedScenario.VISA_HAPPY_PATH), "$12.50")
        assertTrue(result.completedReadOnlyFlow)
        assertFalse(result.hasMalformedTlv)
        assertEquals(CardScheme.VISA, result.selectedApp?.scheme)
        assertEquals(4, result.exchanges.size)
    }

    @Test
    fun runsMastercardHappyPath() {
        val result = runner.run(SimulatedCardTransport(SimulatedScenario.MASTERCARD_HAPPY_PATH), "$48.90")
        assertTrue(result.completedReadOnlyFlow)
        assertFalse(result.hasMalformedTlv)
        assertEquals(CardScheme.MASTERCARD, result.selectedApp?.scheme)
    }

    @Test
    fun relayLatencyScenarioExceedsThreshold() {
        val result = runner.run(SimulatedCardTransport(SimulatedScenario.RELAY_LATENCY), "$120.00")
        assertTrue(result.maxStepLatencyMs >= 400L)
    }

    @Test
    fun truncatedTlvScenarioMarksMalformed() {
        val result = runner.run(SimulatedCardTransport(SimulatedScenario.TRUNCATED_TLV), "$5.00")
        assertTrue(result.hasMalformedTlv)
        assertFalse(result.completedReadOnlyFlow)
    }

    @Test
    fun unsupportedCardReturns6A82AndStopsCleanly() {
        val result = runner.run(SimulatedCardTransport(SimulatedScenario.UNSUPPORTED_CARD), "$5.00")
        assertFalse(result.completedReadOnlyFlow)
        assertEquals("6A82", result.exchanges.first().response?.statusWord?.hex)
        assertEquals(1, result.exchanges.size)
    }
}
