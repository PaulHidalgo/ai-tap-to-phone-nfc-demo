package com.paulhidalgo.taptophone.ai

import com.paulhidalgo.taptophone.emv.EmvStepType
import com.paulhidalgo.taptophone.security.RedactedExchange
import com.paulhidalgo.taptophone.security.RiskLevel

/**
 * Built-in deterministic explainable engine.
 * Runs 100% offline with zero API keys while keeping the exact contract used by future LLM adapters.
 */
class OfflineRuleExplainer : AiExplainerProvider {

    override val providerInfo = AiProviderInfo(
        id = "offline-rule-engine",
        displayName = "Offline Explainer (v1)",
        isOffline = true,
        requiresApiKey = false,
        descriptionEn = "Deterministic bilingual EMV & OpenSec explainer running locally with zero network egress.",
        descriptionEs = "Motor explicable bilingüe EMV y OpenSec ejecutado localmente sin tráfico de red."
    )

    override suspend fun explain(request: AiExplainRequest): AiExplanation {
        val trace = request.trace
        val assessment = request.assessment
        val isEs = request.language == AiLanguage.ES

        val schemeLabel = trace.selectedApp?.scheme?.displayName
            ?: trace.detectedApps.firstOrNull()?.scheme?.displayName
            ?: if (isEs) "Desconocido" else "Unknown"

        val modeLabel = if (trace.isSimulated) {
            if (isEs) "simulado (${trace.scenarioName})" else "simulated (${trace.scenarioName})"
        } else {
            if (isEs) "NFC real (IsoDep solo lectura)" else "live NFC (read-only IsoDep)"
        }

        val summary = if (isEs) {
            buildString {
                append("Sesión en modo $modeLabel por ${trace.amountDisplay}. ")
                if (trace.completedReadOnlyFlow) {
                    append("Se identificó el esquema **$schemeLabel** en ${trace.exchanges.size} paso(s) APDU (${trace.totalLatencyMs} ms). ")
                } else {
                    append("El flujo no pudo completarse (${trace.exchanges.size} paso(s) registrados, ${trace.totalLatencyMs} ms). ")
                }
                append("Antes de entrar a la capa de IA, RedactionPipeline limpió **${trace.totalRedactedFields} campo(s) sensible(s)**.")
            }
        } else {
            buildString {
                append("Session ran in $modeLabel mode for ${trace.amountDisplay}. ")
                if (trace.completedReadOnlyFlow) {
                    append("Identified **$schemeLabel** across ${trace.exchanges.size} APDU step(s) (${trace.totalLatencyMs} ms). ")
                } else {
                    append("The flow did not finish (${trace.exchanges.size} step(s) recorded, ${trace.totalLatencyMs} ms). ")
                }
                append("Before reaching the AI layer, RedactionPipeline scrubbed **${trace.totalRedactedFields} sensitive field(s)**.")
            }
        }

        val stepInsights = trace.exchanges.map { ex -> buildStepInsight(ex, isEs) }

        val securityTakeaway = when (assessment.riskLevel) {
            RiskLevel.LOW -> if (isEs) {
                "Riesgo BAJO (${assessment.riskScore}/100): tiempos de respuesta saludables, TLV consistente y controles OpenSec base activos. Aun así, recuerda que una PoC no reemplaza attestation ni certificación PCI CPoC/MPoC."
            } else {
                "LOW risk (${assessment.riskScore}/100): healthy response timing, valid TLV structure, and baseline OpenSec controls active. Remember a PoC never replaces attestation or PCI CPoC/MPoC certification."
            }

            RiskLevel.MEDIUM -> if (isEs) {
                "Riesgo MEDIO (${assessment.riskScore}/100): se detectaron advertencias de protocolo, latencia o postura del entorno. Revisa los hallazgos antes de confiar en la lectura."
            } else {
                "MEDIUM risk (${assessment.riskScore}/100): protocol, latency, or runtime posture warnings were triggered. Review findings before trusting the read."
            }

            RiskLevel.HIGH -> if (isEs) {
                "Riesgo ALTO (${assessment.riskScore}/100): hay señales críticas (posible latencia tipo relay o TLV truncado/malformado). En un SoftPOS real esta interacción debería abortarse y registrarse como evento de seguridad."
            } else {
                "HIGH risk (${assessment.riskScore}/100): critical indicators detected (relay-like latency spike or malformed/truncated TLV). A production SoftPOS should abort and emit a security alert."
            }
        }

        val nextAction = when {
            trace.hasMalformedTlv -> if (isEs) {
                "Reintenta la lectura manteniendo la tarjeta inmóvil y verifica que el parser nunca asuma longitudes sin validar límites."
            } else {
                "Retry the tap while holding the card steady and verify the parser enforces strict bounds checks."
            }

            trace.maxStepLatencyMs >= 250L -> if (isEs) {
                "En un entorno productivo, aplica límites estrictos de timeout/distance-bounding y correlación con integridad del dispositivo."
            } else {
                "In production, enforce strict timeout/distance-bounding limits and correlate with device attestation."
            }

            trace.hasNonSuccessStatusWord -> if (isEs) {
                "Revisa el status word devuelto (${trace.exchanges.firstOrNull { !it.isSuccess }?.statusWordHex ?: "N/A"}): suele indicar aplicación no soportada o condiciones de uso EMV."
            } else {
                "Inspect the returned status word (${trace.exchanges.firstOrNull { !it.isSuccess }?.statusWordHex ?: "N/A"}): it typically indicates an unsupported app or EMV usage restriction."
            }

            else -> if (isEs) {
                "Explora el escenario de latencia Relay o TLV truncado en el simulador para ver cómo cambia la evaluación de riesgo."
            } else {
                "Try the Relay Latency or Truncated TLV simulator scenario to compare how the risk posture responds."
            }
        }

        return AiExplanation(
            providerInfo = providerInfo,
            executiveSummary = summary,
            stepInsights = stepInsights,
            securityTakeaway = securityTakeaway,
            recommendedNextAction = nextAction
        )
    }

    private fun buildStepInsight(ex: RedactedExchange, isEs: Boolean): AiStepInsight {
        val sw = ex.statusWordHex ?: "ERR"
        val (headline, explanation) = when (ex.stepType) {
            EmvStepType.SELECT_PPSE -> if (isEs) {
                "Descubrimiento de apps (PPSE) · SW $sw" to
                    if (ex.isSuccess) {
                        "La tarjeta expuso el directorio contactless 2PAY.SYS.DDF01 en ${ex.latencyMs} ms, permitiendo listar los AIDs compatibles."
                    } else {
                        "No se obtuvo el directorio PPSE ($sw). Puede tratarse de una tarjeta no EMV, un tag NFC genérico o un retiro prematuro."
                    }
            } else {
                "App discovery (PPSE) · SW $sw" to
                    if (ex.isSuccess) {
                        "The card exposed the contactless directory 2PAY.SYS.DDF01 in ${ex.latencyMs} ms so compatible payment AIDs can be listed."
                    } else {
                        "PPSE directory lookup did not succeed ($sw). This may be a non-EMV NFC tag, unsupported card, or early removal."
                    }
            }

            EmvStepType.SELECT_AID -> if (isEs) {
                "Selección de aplicación (AID) · SW $sw" to
                    if (ex.isSuccess) {
                        "Se seleccionó la aplicación EMV solicitada (${ex.latencyMs} ms). La tarjeta devuelve etiquetas como FCI/PDOL para negociar capacidades."
                    } else {
                        "La tarjeta rechazó la selección de esta aplicación ($sw)."
                    }
            } else {
                "Application selection (AID) · SW $sw" to
                    if (ex.isSuccess) {
                        "Selected the requested EMV payment application (${ex.latencyMs} ms). The card returns FCI/PDOL metadata to negotiate capabilities."
                    } else {
                        "The card rejected selecting this application ($sw)."
                    }
            }

            EmvStepType.GET_PROCESSING_OPTIONS -> if (isEs) {
                "Opciones de procesamiento (GPO) · SW $sw" to
                    if (ex.isSuccess) {
                        "Consulta de solo lectura con PDOL vacío (${ex.latencyMs} ms) para inspeccionar AIP/AFL. No genera criptogramas ni autoriza cobros."
                    } else {
                        "GPO respondió $sw (normal en muchas tarjetas cuando exigen un PDOL específico con monto/país/TTQ)."
                    }
            } else {
                "Processing options (GPO) · SW $sw" to
                    if (ex.isSuccess) {
                        "Read-only query with empty PDOL (${ex.latencyMs} ms) to inspect AIP/AFL. No cryptogram is generated and no payment is authorized."
                    } else {
                        "GPO returned $sw (common on real cards requiring a terminal-populated PDOL such as amount, country, or TTQ)."
                    }
            }

            EmvStepType.READ_RECORD -> if (isEs) {
                "Lectura de registro · SW $sw" to
                    if (ex.redactedFieldCount > 0) {
                        "Se leyeron metadatos del registro y RedactionPipeline ocultó ${ex.redactedFieldCount} campo(s) sensible(s) automáticamente."
                    } else {
                        "Lectura de registro completada en ${ex.latencyMs} ms con estado $sw."
                    }
            } else {
                "Record read · SW $sw" to
                    if (ex.redactedFieldCount > 0) {
                        "Read record metadata and RedactionPipeline automatically scrubbed ${ex.redactedFieldCount} sensitive field(s)."
                    } else {
                        "Record read finished in ${ex.latencyMs} ms with status $sw."
                    }
            }

            EmvStepType.OTHER -> if (isEs) {
                "Intercambio APDU · SW $sw" to "Comando adicional completado en ${ex.latencyMs} ms."
            } else {
                "APDU exchange · SW $sw" to "Additional command completed in ${ex.latencyMs} ms."
            }
        }

        val suffix = when {
            ex.isMalformedTlv -> if (isEs) " ⚠️ Respuesta TLV truncada/inválida." else " ⚠️ Truncated/invalid TLV payload."
            ex.latencyMs >= 250L -> if (isEs) " ⚠️ Latencia atípica (${ex.latencyMs} ms)." else " ⚠️ Unusual latency (${ex.latencyMs} ms)."
            else -> ""
        }

        return AiStepInsight(
            stepIndex = ex.index,
            stepType = ex.stepType,
            headline = headline,
            explanation = explanation + suffix
        )
    }
}
