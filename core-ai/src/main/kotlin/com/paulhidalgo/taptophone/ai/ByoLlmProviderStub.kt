package com.paulhidalgo.taptophone.ai

/**
 * Reference pluggable contract for connecting a BYO-API cloud LLM (e.g. Gemini, OpenAI)
 * or a local SLM endpoint (e.g. Ollama) strictly AFTER RedactionPipeline runs.
 *
 * Intentionally contains zero hardcoded keys and performs zero network requests in the MVP.
 */
class ByoLlmProviderStub(
    private val fallback: AiExplainerProvider = OfflineRuleExplainer()
) : AiExplainerProvider {

    override val providerInfo = AiProviderInfo(
        id = "byo-llm-adapter",
        displayName = "BYO-LLM Adapter (Pluggable)",
        isOffline = false,
        requiresApiKey = true,
        descriptionEn = "Ready-to-wire interface for Gemini / OpenAI / local Ollama consuming only RedactedSessionTrace.",
        descriptionEs = "Interfaz lista para conectar Gemini / OpenAI / Ollama local usando únicamente RedactedSessionTrace."
    )

    override suspend fun explain(request: AiExplainRequest): AiExplanation {
        // In a post-MVP iteration, serialize `request.trace` (already redacted!) into a prompt
        // and send it to the user's configured LLM endpoint. For the MVP we fall back cleanly.
        return fallback.explain(request).copy(
            providerInfo = providerInfo
        )
    }

    /**
     * Generates the sanitized prompt payload demonstrating what an external LLM would receive.
     */
    fun buildRedactedPromptPreview(request: AiExplainRequest): String = buildString {
        appendLine("SYSTEM: You are a mobile payments security assistant. Explain the redacted EMV trace.")
        appendLine("LANGUAGE: ${request.language.name}")
        appendLine("MODE: ${if (request.trace.isSimulated) "SIMULATED" else "LIVE_READ_ONLY"}")
        appendLine("REDACTED_FIELDS_REMOVED: ${request.trace.totalRedactedFields}")
        appendLine("RISK_SCORE: ${request.assessment.riskScore} (${request.assessment.riskLevel})")
        request.trace.exchanges.forEach { ex ->
            appendLine("STEP ${ex.index}: ${ex.label} -> SW=${ex.statusWordHex ?: "ERR"} (${ex.latencyMs}ms)")
            appendLine("  RESP_HEX_SCRUBBED: ${ex.redactedResponseHex}")
        }
    }
}
