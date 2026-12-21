package com.paulhidalgo.taptophone.ai

import com.paulhidalgo.taptophone.emv.EmvStepType
import com.paulhidalgo.taptophone.security.RedactedSessionTrace
import com.paulhidalgo.taptophone.security.SecurityAssessment

enum class AiLanguage {
    EN,
    ES
}

data class AiProviderInfo(
    val id: String,
    val displayName: String,
    val isOffline: Boolean,
    val requiresApiKey: Boolean,
    val descriptionEn: String,
    val descriptionEs: String
)

data class AiExplainRequest(
    val trace: RedactedSessionTrace,
    val assessment: SecurityAssessment,
    val language: AiLanguage
)

data class AiStepInsight(
    val stepIndex: Int,
    val stepType: EmvStepType,
    val headline: String,
    val explanation: String
)

data class AiExplanation(
    val providerInfo: AiProviderInfo,
    val executiveSummary: String,
    val stepInsights: List<AiStepInsight>,
    val securityTakeaway: String,
    val recommendedNextAction: String
)
