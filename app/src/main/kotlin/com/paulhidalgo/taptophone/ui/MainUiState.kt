package com.paulhidalgo.taptophone.ui

import com.paulhidalgo.taptophone.ai.AiExplanation
import com.paulhidalgo.taptophone.ai.AiLanguage
import com.paulhidalgo.taptophone.nfc.SimulatedScenario
import com.paulhidalgo.taptophone.security.DevicePosture
import com.paulhidalgo.taptophone.security.RedactedSessionTrace
import com.paulhidalgo.taptophone.security.SecurityAssessment
import com.paulhidalgo.taptophone.security.SecurityControl

enum class AppTab {
    TAP,
    INSPECTOR,
    AI_SECURITY
}

enum class TransportMode {
    SIMULATOR,
    LIVE_NFC
}

data class MainUiState(
    val activeTab: AppTab = AppTab.TAP,
    val darkTheme: Boolean = true,
    val language: AiLanguage = AiLanguage.EN,
    val transportMode: TransportMode = TransportMode.SIMULATOR,
    val selectedScenario: SimulatedScenario = SimulatedScenario.VISA_HAPPY_PATH,
    val amountDisplay: String = "$12.50",
    val isScanning: Boolean = false,
    val posture: DevicePosture = DevicePosture(
        nfcHardwarePresent = false,
        nfcEnabled = false,
        isDebuggableBuild = true,
        isEmulatorSuspected = false,
        flagSecureEnabled = true
    ),
    val postureControls: List<SecurityControl> = emptyList(),
    val latestTrace: RedactedSessionTrace? = null,
    val latestAssessment: SecurityAssessment? = null,
    val latestExplanation: AiExplanation? = null,
    val redactedPromptPreview: String = "",
    val showPromptPreview: Boolean = false,
    val errorMessage: String? = null
)
