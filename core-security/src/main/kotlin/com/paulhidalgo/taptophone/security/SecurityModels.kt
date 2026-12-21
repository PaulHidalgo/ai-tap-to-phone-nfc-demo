package com.paulhidalgo.taptophone.security

import com.paulhidalgo.taptophone.emv.DetectedApplication
import com.paulhidalgo.taptophone.emv.EmvStepType

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH
}

enum class ControlStatus {
    PASS,
    WARN,
    FAIL,
    INFO
}

data class SecurityControl(
    val id: String,
    val standard: String,
    val titleEn: String,
    val titleEs: String,
    val status: ControlStatus,
    val detailEn: String,
    val detailEs: String
)

data class DevicePosture(
    val nfcHardwarePresent: Boolean,
    val nfcEnabled: Boolean,
    val isDebuggableBuild: Boolean,
    val isEmulatorSuspected: Boolean,
    val flagSecureEnabled: Boolean,
    val persistenceDisabled: Boolean = true
)

data class RedactedTlvItem(
    val tagHex: String,
    val tagName: String,
    val displayValue: String,
    val wasRedacted: Boolean,
    val depth: Int
)

data class RedactedExchange(
    val index: Int,
    val stepType: EmvStepType,
    val label: String,
    val commandHex: String,
    val redactedResponseHex: String,
    val statusWordHex: String?,
    val statusDescription: String?,
    val isSuccess: Boolean,
    val latencyMs: Long,
    val tlvItems: List<RedactedTlvItem>,
    val isMalformedTlv: Boolean,
    val tlvErrorMessage: String?,
    val transportError: String?,
    val redactedFieldCount: Int
)

/**
 * Privacy-safe representation produced by RedactionPipeline.
 * This is the ONLY trace model allowed to cross into :core-ai or UI rendering.
 */
data class RedactedSessionTrace(
    val sessionId: String,
    val amountDisplay: String,
    val isSimulated: Boolean,
    val scenarioName: String,
    val transportLabel: String,
    val totalLatencyMs: Long,
    val maxStepLatencyMs: Long,
    val detectedApps: List<DetectedApplication>,
    val selectedApp: DetectedApplication?,
    val exchanges: List<RedactedExchange>,
    val totalRedactedFields: Int,
    val completedReadOnlyFlow: Boolean,
    val fatalError: String?
) {
    val hasMalformedTlv: Boolean
        get() = exchanges.any { it.isMalformedTlv }

    val hasNonSuccessStatusWord: Boolean
        get() = exchanges.any { it.statusWordHex != null && !it.isSuccess }
}

enum class FindingSeverity {
    INFO,
    WARNING,
    HIGH
}

data class SecurityFinding(
    val code: String,
    val severity: FindingSeverity,
    val standardRef: String,
    val titleEn: String,
    val titleEs: String,
    val detailEn: String,
    val detailEs: String
)

data class SecurityAssessment(
    val riskScore: Int,
    val riskLevel: RiskLevel,
    val findings: List<SecurityFinding>,
    val controls: List<SecurityControl>
)
