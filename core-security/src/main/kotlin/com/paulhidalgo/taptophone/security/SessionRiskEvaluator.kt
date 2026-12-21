package com.paulhidalgo.taptophone.security

/**
 * Evaluates a redacted EMV session trace together with runtime device posture
 * and maps results to open security references (OWASP MASVS v2 & PCI CPoC principles).
 */
object SessionRiskEvaluator {
    private const val RELAY_LATENCY_THRESHOLD_MS = 250L
    private const val ELEVATED_LATENCY_THRESHOLD_MS = 150L

    fun evaluatePostureOnly(posture: DevicePosture): List<SecurityControl> = listOf(
        SecurityControl(
            id = "MASVS-STORAGE-1",
            standard = "OWASP MASVS-STORAGE",
            titleEn = "Zero card data persistence",
            titleEs = "Cero persistencia de datos de tarjeta",
            status = if (posture.persistenceDisabled) ControlStatus.PASS else ControlStatus.FAIL,
            detailEn = "All APDU/TLV traces live strictly in volatile memory and are discarded on reset/exit.",
            detailEs = "Las trazas APDU/TLV viven solo en memoria volátil y se descartan al reiniciar o salir."
        ),
        SecurityControl(
            id = "MASVS-PLATFORM-3",
            standard = "OWASP MASVS-PLATFORM",
            titleEn = "Screen capture protection (FLAG_SECURE)",
            titleEs = "Protección de captura (FLAG_SECURE)",
            status = if (posture.flagSecureEnabled) ControlStatus.PASS else ControlStatus.WARN,
            detailEn = if (posture.flagSecureEnabled) {
                "FLAG_SECURE is active to prevent screenshots and screen recording of traces."
            } else {
                "FLAG_SECURE is disabled — enable before testing with real cards."
            },
            detailEs = if (posture.flagSecureEnabled) {
                "FLAG_SECURE activo para bloquear capturas y grabación de pantalla sobre las trazas."
            } else {
                "FLAG_SECURE desactivado — actívalo antes de probar con tarjetas reales."
            }
        ),
        SecurityControl(
            id = "CPOC-ENV-1",
            standard = "PCI CPoC (Principle)",
            titleEn = "Runtime build & environment integrity",
            titleEs = "Integridad de build y entorno",
            status = when {
                posture.isEmulatorSuspected -> ControlStatus.WARN
                posture.isDebuggableBuild -> ControlStatus.INFO
                else -> ControlStatus.PASS
            },
            detailEn = when {
                posture.isEmulatorSuspected -> "Emulator environment detected — simulated transport recommended."
                posture.isDebuggableBuild -> "Debuggable PoC build detected. Production SoftPOS requires signed release + attestation."
                else -> "Non-debuggable physical device environment detected."
            },
            detailEs = when {
                posture.isEmulatorSuspected -> "Entorno de emulador detectado — se recomienda usar el modo simulador."
                posture.isDebuggableBuild -> "Build debuggable de PoC. Un SoftPOS real requiere release firmado + attestation."
                else -> "Dispositivo físico en build no debuggable detectado."
            }
        ),
        SecurityControl(
            id = "NFC-READY-1",
            standard = "Android NFC / EMV",
            titleEn = "Contactless radio readiness",
            titleEs = "Disponibilidad de radio NFC",
            status = when {
                posture.nfcHardwarePresent && posture.nfcEnabled -> ControlStatus.PASS
                posture.nfcHardwarePresent && !posture.nfcEnabled -> ControlStatus.WARN
                else -> ControlStatus.INFO
            },
            detailEn = when {
                posture.nfcHardwarePresent && posture.nfcEnabled -> "NFC hardware is present and enabled for read-only IsoDep."
                posture.nfcHardwarePresent -> "NFC hardware exists but is turned off in Android settings."
                else -> "No NFC hardware detected; built-in simulator remains available."
            },
            detailEs = when {
                posture.nfcHardwarePresent && posture.nfcEnabled -> "Hardware NFC disponible y activo para lectura IsoDep."
                posture.nfcHardwarePresent -> "Hay NFC en el dispositivo, pero está desactivado en ajustes."
                else -> "Sin hardware NFC; el modo simulador integrado está disponible."
            }
        )
    )

    fun evaluate(trace: RedactedSessionTrace, posture: DevicePosture): SecurityAssessment {
        val findings = mutableListOf<SecurityFinding>()
        var score = 0

        if (trace.totalRedactedFields > 0) {
            findings.add(
                SecurityFinding(
                    code = "REDACTION_APPLIED",
                    severity = FindingSeverity.INFO,
                    standardRef = "OWASP MASVS-PRIVACY",
                    titleEn = "${trace.totalRedactedFields} sensitive field(s) scrubbed",
                    titleEs = "${trace.totalRedactedFields} campo(s) sensible(s) redactado(s)",
                    detailEn = "RedactionPipeline masked PAN and stripped sensitive tags from both TLV items and raw APDU hex.",
                    detailEs = "RedactionPipeline enmascaró el PAN y limpió tags sensibles tanto en TLV como en el hex APDU."
                )
            )
        }

        if (trace.maxStepLatencyMs >= RELAY_LATENCY_THRESHOLD_MS) {
            score += 45
            findings.add(
                SecurityFinding(
                    code = "RELAY_LATENCY_SPIKE",
                    severity = FindingSeverity.HIGH,
                    standardRef = "EMV Contactless / Relay Mitigation",
                    titleEn = "Abnormally high APDU latency (${trace.maxStepLatencyMs} ms)",
                    titleEs = "Latencia APDU anormalmente alta (${trace.maxStepLatencyMs} ms)",
                    detailEn = "Threshold is ${RELAY_LATENCY_THRESHOLD_MS} ms. Sustained delays can indicate a contactless relay proxy or RF instability.",
                    detailEs = "El umbral es ${RELAY_LATENCY_THRESHOLD_MS} ms. Demoras altas pueden indicar un ataque relay o inestabilidad RF."
                )
            )
        } else if (trace.maxStepLatencyMs >= ELEVATED_LATENCY_THRESHOLD_MS) {
            score += 20
            findings.add(
                SecurityFinding(
                    code = "ELEVATED_LATENCY",
                    severity = FindingSeverity.WARNING,
                    standardRef = "EMV Contactless",
                    titleEn = "Elevated APDU latency (${trace.maxStepLatencyMs} ms)",
                    titleEs = "Latencia APDU elevada (${trace.maxStepLatencyMs} ms)",
                    detailEn = "Keep the card steady near the antenna; monitor repeated spikes for distance-bounding risk.",
                    detailEs = "Mantén la tarjeta firme cerca de la antena; vigila picos repetidos por posible riesgo de proximidad."
                )
            )
        }

        if (trace.hasMalformedTlv) {
            score += 40
            findings.add(
                SecurityFinding(
                    code = "MALFORMED_TLV",
                    severity = FindingSeverity.HIGH,
                    standardRef = "OWASP MASVS-CODE / EMV Book 3",
                    titleEn = "Malformed or truncated BER-TLV detected",
                    titleEs = "BER-TLV malformado o truncado detectado",
                    detailEn = "Safe parser rejected incomplete payload bounds without crashing. Treat card response as untrusted.",
                    detailEs = "El parser seguro detectó límites incompletos sin fallar. Trata la respuesta como no confiable."
                )
            )
        }

        val failedSteps = trace.exchanges.filter { it.transportError != null }
        if (failedSteps.isNotEmpty() || trace.fatalError != null) {
            score += 30
            findings.add(
                SecurityFinding(
                    code = "TRANSPORT_ERROR",
                    severity = FindingSeverity.WARNING,
                    standardRef = "ISO/IEC 14443-4",
                    titleEn = "Incomplete NFC transport exchange",
                    titleEs = "Intercambio NFC incompleto",
                    detailEn = trace.fatalError ?: failedSteps.firstNotNullOfOrNull { it.transportError }.orEmpty(),
                    detailEs = trace.fatalError ?: failedSteps.firstNotNullOfOrNull { it.transportError }.orEmpty()
                )
            )
        }

        if (trace.hasNonSuccessStatusWord) {
            score += 20
            val sws = trace.exchanges.filter { it.statusWordHex != null && !it.isSuccess }
                .joinToString(", ") { "${it.statusWordHex}" }
            findings.add(
                SecurityFinding(
                    code = "NON_9000_SW",
                    severity = FindingSeverity.WARNING,
                    standardRef = "EMV Book 1 / ISO 7816-4",
                    titleEn = "Non-success status word ($sws)",
                    titleEs = "Status word no exitoso ($sws)",
                    detailEn = "One or more commands returned a warning/error status instead of 9000.",
                    detailEs = "Uno o más comandos devolvieron un estado de advertencia/error en lugar de 9000."
                )
            )
        }

        if (posture.isEmulatorSuspected) {
            score += 10
        }
        if (posture.isDebuggableBuild) {
            score += 5
        }
        if (!posture.flagSecureEnabled) {
            score += 10
        }

        val clamped = score.coerceIn(0, 100)
        val riskLevel = when {
            clamped >= 45 -> RiskLevel.HIGH
            clamped >= 20 -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }

        val controls = evaluatePostureOnly(posture) + listOf(
            SecurityControl(
                id = "MASVS-PRIVACY-1",
                standard = "OWASP MASVS-PRIVACY",
                titleEn = "Redaction-First AI boundary",
                titleEs = "Frontera IA Redaction-First",
                status = ControlStatus.PASS,
                detailEn = "AI layer only accepts RedactedSessionTrace; raw EmvSessionResult is architecturally isolated.",
                detailEs = "La capa IA solo recibe RedactedSessionTrace; el resultado crudo queda aislado por arquitectura."
            ),
            SecurityControl(
                id = "CPOC-FLOW-1",
                standard = "PCI CPoC (Principle)",
                titleEn = "Read-only PoC boundary (no PAN/PIN/crypto)",
                titleEs = "Límite PoC solo lectura (sin PIN/cripto)",
                status = ControlStatus.PASS,
                detailEn = "No CVM/PIN capture, no payment cryptograms generated, and no acquiring endpoint called.",
                detailEs = "No captura PIN/CVM, no genera criptogramas de pago ni conecta con adquirentes."
            )
        )

        return SecurityAssessment(
            riskScore = clamped,
            riskLevel = riskLevel,
            findings = findings,
            controls = controls
        )
    }
}
