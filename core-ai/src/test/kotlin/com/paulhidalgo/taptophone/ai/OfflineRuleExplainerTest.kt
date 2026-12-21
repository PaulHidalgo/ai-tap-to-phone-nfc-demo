package com.paulhidalgo.taptophone.ai

import com.paulhidalgo.taptophone.emv.EmvStepType
import com.paulhidalgo.taptophone.security.DevicePosture
import com.paulhidalgo.taptophone.security.RedactedExchange
import com.paulhidalgo.taptophone.security.RedactedSessionTrace
import com.paulhidalgo.taptophone.security.SessionRiskEvaluator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRuleExplainerTest {

    @Test
    fun generatesBilingualExplanationsAndSanitizedPromptPreview() = runBlocking {
        val trace = RedactedSessionTrace(
            sessionId = "AI01",
            amountDisplay = "$25.00",
            isSimulated = true,
            scenarioName = "Visa Test",
            transportLabel = "Sim",
            totalLatencyMs = 45L,
            maxStepLatencyMs = 45L,
            detectedApps = emptyList(),
            selectedApp = null,
            exchanges = listOf(
                RedactedExchange(
                    index = 1,
                    stepType = EmvStepType.SELECT_PPSE,
                    label = "SELECT PPSE",
                    commandHex = "00 A4 04 00",
                    redactedResponseHex = "•• •• 90 00",
                    statusWordHex = "9000",
                    statusDescription = "OK",
                    isSuccess = true,
                    latencyMs = 45L,
                    tlvItems = emptyList(),
                    isMalformedTlv = false,
                    tlvErrorMessage = null,
                    transportError = null,
                    redactedFieldCount = 2
                )
            ),
            totalRedactedFields = 2,
            completedReadOnlyFlow = true,
            fatalError = null
        )
        val posture = DevicePosture(
            nfcHardwarePresent = true,
            nfcEnabled = true,
            isDebuggableBuild = false,
            isEmulatorSuspected = false,
            flagSecureEnabled = true
        )
        val assessment = SessionRiskEvaluator.evaluate(trace, posture)
        val explainer = OfflineRuleExplainer()

        val esResult = explainer.explain(AiExplainRequest(trace, assessment, AiLanguage.ES))
        assertTrue(esResult.executiveSummary.contains("Sesión"))
        assertTrue(esResult.executiveSummary.contains("2"))

        val enResult = explainer.explain(AiExplainRequest(trace, assessment, AiLanguage.EN))
        assertTrue(enResult.executiveSummary.contains("Session"))

        val stub = ByoLlmProviderStub(explainer)
        val preview = stub.buildRedactedPromptPreview(AiExplainRequest(trace, assessment, AiLanguage.EN))
        assertTrue(preview.contains("REDACTED_FIELDS_REMOVED: 2"))
        assertFalse(preview.contains("4111111111111111"))
    }
}
