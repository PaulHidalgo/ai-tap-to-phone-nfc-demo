package com.paulhidalgo.taptophone.ai

/**
 * Pluggable AI explainer boundary.
 *
 * Security invariant: implementations can ONLY receive a RedactedSessionTrace
 * wrapped in AiExplainRequest. Raw EMV card responses are never exposed to :core-ai.
 */
interface AiExplainerProvider {
    val providerInfo: AiProviderInfo

    suspend fun explain(request: AiExplainRequest): AiExplanation
}
