package com.paulhidalgo.taptophone.ui

import android.nfc.tech.IsoDep
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulhidalgo.taptophone.ai.AiExplainRequest
import com.paulhidalgo.taptophone.ai.AiExplainerProvider
import com.paulhidalgo.taptophone.ai.AiLanguage
import com.paulhidalgo.taptophone.ai.ByoLlmProviderStub
import com.paulhidalgo.taptophone.ai.OfflineRuleExplainer
import com.paulhidalgo.taptophone.nfc.EmvSessionRunner
import com.paulhidalgo.taptophone.nfc.IsoDepTransport
import com.paulhidalgo.taptophone.nfc.NfcTransport
import com.paulhidalgo.taptophone.nfc.SimulatedCardTransport
import com.paulhidalgo.taptophone.nfc.SimulatedScenario
import com.paulhidalgo.taptophone.security.DevicePosture
import com.paulhidalgo.taptophone.security.RedactionPipeline
import com.paulhidalgo.taptophone.security.SessionRiskEvaluator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Coordinates NFC session execution, Redaction-First sanitization, risk assessment,
 * and offline AI explanation. All session traces live exclusively in volatile memory.
 */
class MainViewModel(
    private val sessionRunner: EmvSessionRunner = EmvSessionRunner(readSampleRecordAfterGpo = true),
    private val aiExplainer: AiExplainerProvider = OfflineRuleExplainer(),
    private val promptPreviewAdapter: ByoLlmProviderStub = ByoLlmProviderStub()
) : ViewModel() {

    private val defaultLang = if (Locale.getDefault().language.startsWith("es")) {
        AiLanguage.ES
    } else {
        AiLanguage.EN
    }

    private val _uiState = MutableStateFlow(MainUiState(language = defaultLang))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun updatePosture(posture: DevicePosture) {
        val postureControls = SessionRiskEvaluator.evaluatePostureOnly(posture)
        _uiState.update { state ->
            state.copy(posture = posture, postureControls = postureControls)
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun selectMode(mode: TransportMode) {
        _uiState.update { it.copy(transportMode = mode, errorMessage = null) }
    }

    fun selectScenario(scenario: SimulatedScenario) {
        _uiState.update { it.copy(selectedScenario = scenario, errorMessage = null) }
    }

    fun selectAmount(amount: String) {
        _uiState.update { it.copy(amountDisplay = amount) }
    }

    fun togglePromptPreview() {
        _uiState.update { it.copy(showPromptPreview = !it.showPromptPreview) }
    }

    fun clearSession() {
        _uiState.update {
            it.copy(
                latestTrace = null,
                latestAssessment = null,
                latestExplanation = null,
                redactedPromptPreview = "",
                showPromptPreview = false,
                errorMessage = null
            )
        }
    }

    fun runSimulatedTap() {
        if (_uiState.value.isScanning) return
        val scenario = _uiState.value.selectedScenario
        val amount = _uiState.value.amountDisplay
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.update { it.copy(isScanning = true, errorMessage = null) }
            // Brief visual pulse so the NFC tap transition feels natural
            delay(450L)
            SimulatedCardTransport(scenario).use { transport ->
                executeTransportSession(transport, amount)
            }
        }
    }

    fun onLiveIsoDepTag(isoDep: IsoDep) {
        if (_uiState.value.transportMode != TransportMode.LIVE_NFC) return
        if (_uiState.value.isScanning) return
        val amount = _uiState.value.amountDisplay
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isScanning = true, errorMessage = null) }
            try {
                IsoDepTransport(isoDep).use { transport ->
                    executeTransportSession(transport, amount)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        errorMessage = e.message ?: "Unable to connect to contactless card"
                    )
                }
            }
        }
    }

    private suspend fun executeTransportSession(transport: NfcTransport, amount: String) {
        val rawSession = sessionRunner.run(transport, amount)
        // Architectural invariant: immediately redact in memory before exposing to UI or AI.
        val redactedTrace = RedactionPipeline.redact(rawSession)
        val currentState = _uiState.value
        val assessment = SessionRiskEvaluator.evaluate(redactedTrace, currentState.posture)
        val aiRequest = AiExplainRequest(
            trace = redactedTrace,
            assessment = assessment,
            language = currentState.language
        )
        val explanation = aiExplainer.explain(aiRequest)
        val promptPreview = promptPreviewAdapter.buildRedactedPromptPreview(aiRequest)

        _uiState.update {
            it.copy(
                isScanning = false,
                latestTrace = redactedTrace,
                latestAssessment = assessment,
                latestExplanation = explanation,
                redactedPromptPreview = promptPreview,
                errorMessage = null
            )
        }
    }
}
