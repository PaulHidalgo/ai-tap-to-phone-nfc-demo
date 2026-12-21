package com.paulhidalgo.taptophone.security

import com.paulhidalgo.taptophone.emv.EmvStepType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRiskEvaluatorTest {

    private val securePosture = DevicePosture(
        nfcHardwarePresent = true,
        nfcEnabled = true,
        isDebuggableBuild = false,
        isEmulatorSuspected = false,
        flagSecureEnabled = true,
        persistenceDisabled = true
    )

    @Test
    fun healthyTraceOnPhysicalDeviceIsLowRisk() {
        val trace = buildTrace(maxLatencyMs = 35L, malformed = false)
        val assessment = SessionRiskEvaluator.evaluate(trace, securePosture)
        assertEquals(RiskLevel.LOW, assessment.riskLevel)
        assertEquals(0, assessment.riskScore)
    }

    @Test
    fun relayLatencySpikeTriggersHighRisk() {
        val trace = buildTrace(maxLatencyMs = 420L, malformed = false)
        val assessment = SessionRiskEvaluator.evaluate(trace, securePosture)
        assertEquals(RiskLevel.HIGH, assessment.riskLevel)
        assertTrue(assessment.findings.any { it.code == "RELAY_LATENCY_SPIKE" })
    }

    @Test
    fun malformedTlvTriggersHighRiskFinding() {
        val trace = buildTrace(maxLatencyMs = 30L, malformed = true)
        val assessment = SessionRiskEvaluator.evaluate(trace, securePosture)
        assertTrue(assessment.findings.any { it.code == "MALFORMED_TLV" })
        assertTrue(assessment.riskScore >= 40)
    }

    private fun buildTrace(maxLatencyMs: Long, malformed: Boolean): RedactedSessionTrace =
        RedactedSessionTrace(
            sessionId = "RISK01",
            amountDisplay = "$10.00",
            isSimulated = true,
            scenarioName = "Test",
            transportLabel = "Test",
            totalLatencyMs = maxLatencyMs,
            maxStepLatencyMs = maxLatencyMs,
            detectedApps = emptyList(),
            selectedApp = null,
            exchanges = listOf(
                RedactedExchange(
                    index = 1,
                    stepType = EmvStepType.GET_PROCESSING_OPTIONS,
                    label = "GPO",
                    commandHex = "80 A8 00 00 02 83 00 00",
                    redactedResponseHex = "90 00",
                    statusWordHex = "9000",
                    statusDescription = "OK",
                    isSuccess = true,
                    latencyMs = maxLatencyMs,
                    tlvItems = emptyList(),
                    isMalformedTlv = malformed,
                    tlvErrorMessage = if (malformed) "Truncated value" else null,
                    transportError = null,
                    redactedFieldCount = 0
                )
            ),
            totalRedactedFields = 0,
            completedReadOnlyFlow = !malformed,
            fatalError = null
        )
}
