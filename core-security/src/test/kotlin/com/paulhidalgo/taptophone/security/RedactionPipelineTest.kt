package com.paulhidalgo.taptophone.security

import com.paulhidalgo.taptophone.emv.ApduResponse
import com.paulhidalgo.taptophone.emv.BerTlvParser
import com.paulhidalgo.taptophone.emv.EmvCommands
import com.paulhidalgo.taptophone.emv.EmvExchange
import com.paulhidalgo.taptophone.emv.EmvSessionResult
import com.paulhidalgo.taptophone.emv.HexUtils.hexToBytes
import com.paulhidalgo.taptophone.emv.StatusWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactionPipelineTest {

    @Test
    fun masksPanAndScrubsSensitiveDataFromTlvAndRawHex() {
        val rawPan = "4111111111111111"
        val rawTrack2 = "4111111111111111D291220100000000000F"
        val payload = (
            "7024" +
                "5A08$rawPan" +
                "5F2403291231" +
                "5712$rawTrack2"
            ).hexToBytes()

        val response = ApduResponse(payload, StatusWord(0x90, 0x00), latencyMs = 22L)
        val exchange = EmvExchange(
            index = 1,
            command = EmvCommands.readRecord(1, 1),
            response = response,
            tlvResult = BerTlvParser.parse(payload)
        )
        val session = EmvSessionResult(
            sessionId = "TEST0001",
            amountDisplay = "$12.50",
            isSimulated = true,
            scenarioName = "Unit Test",
            transportLabel = "Test",
            startedAtEpochMs = 0L,
            totalLatencyMs = 22L,
            exchanges = listOf(exchange),
            detectedApps = emptyList(),
            selectedApp = null,
            completedReadOnlyFlow = true
        )

        val redacted = RedactionPipeline.redact(session)
        assertEquals(3, redacted.totalRedactedFields)

        val ex = redacted.exchanges.first()
        val panItem = ex.tlvItems.first { it.tagHex == "5A" }
        assertEquals("•••• •••• •••• 1111", panItem.displayValue)
        assertTrue(panItem.wasRedacted)

        val track2Item = ex.tlvItems.first { it.tagHex == "57" }
        assertTrue(track2Item.displayValue.contains(RedactionPipeline.REDACTED_PLACEHOLDER))

        // Critical invariant: raw PAN & Track 2 hex MUST NOT survive inside redactedResponseHex
        val compactScrubbed = ex.redactedResponseHex.replace(" ", "")
        assertFalse("Raw PAN leaked into scrubbed response hex", compactScrubbed.contains(rawPan))
        assertFalse("Raw Track 2 leaked into scrubbed response hex", compactScrubbed.contains(rawTrack2))
        assertTrue(ex.redactedResponseHex.contains("••"))
    }
}
