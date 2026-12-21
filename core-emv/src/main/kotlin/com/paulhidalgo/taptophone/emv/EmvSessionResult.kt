package com.paulhidalgo.taptophone.emv

data class DetectedApplication(
    val aidHex: String,
    val label: String?,
    val priority: Int?,
    val scheme: CardScheme
)

data class EmvExchange(
    val index: Int,
    val command: ApduCommand,
    val response: ApduResponse?,
    val tlvResult: TlvParseResult,
    val error: String? = null
)

data class EmvSessionResult(
    val sessionId: String,
    val amountDisplay: String,
    val isSimulated: Boolean,
    val scenarioName: String,
    val transportLabel: String,
    val startedAtEpochMs: Long,
    val totalLatencyMs: Long,
    val exchanges: List<EmvExchange>,
    val detectedApps: List<DetectedApplication>,
    val selectedApp: DetectedApplication?,
    val completedReadOnlyFlow: Boolean,
    val fatalError: String? = null
) {
    val allParsedNodes: List<TlvNode>
        get() = exchanges.flatMap { it.tlvResult.nodes.flatMap(TlvNode::flatten) }

    val hasMalformedTlv: Boolean
        get() = exchanges.any { it.tlvResult.isMalformed }

    val hasNonSuccessStatusWord: Boolean
        get() = exchanges.any { it.response != null && !it.response.statusWord.isSuccess }

    val maxStepLatencyMs: Long
        get() = exchanges.maxOfOrNull { it.response?.latencyMs ?: 0L } ?: 0L
}
