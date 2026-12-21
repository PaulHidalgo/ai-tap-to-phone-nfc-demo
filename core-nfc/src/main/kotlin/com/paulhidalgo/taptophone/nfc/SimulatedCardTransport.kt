package com.paulhidalgo.taptophone.nfc

import com.paulhidalgo.taptophone.emv.ApduCommand
import com.paulhidalgo.taptophone.emv.ApduResponse
import com.paulhidalgo.taptophone.emv.EmvCommands
import com.paulhidalgo.taptophone.emv.EmvStepType
import com.paulhidalgo.taptophone.emv.HexUtils.hexToBytes
import com.paulhidalgo.taptophone.emv.StatusWord
import java.io.IOException

enum class SimulatedScenario(
    val id: String,
    val titleEn: String,
    val titleEs: String,
    val subtitleEn: String,
    val subtitleEs: String
) {
    VISA_HAPPY_PATH(
        id = "visa_ok",
        titleEn = "Visa Contactless (OK)",
        titleEs = "Visa Contactless (OK)",
        subtitleEn = "Healthy PPSE → AID → GPO → redacted record",
        subtitleEs = "Flujo sano PPSE → AID → GPO → registro redactado"
    ),
    MASTERCARD_HAPPY_PATH(
        id = "mc_ok",
        titleEn = "Mastercard PayPass (OK)",
        titleEs = "Mastercard PayPass (OK)",
        subtitleEn = "Includes PDOL + simulated PAN/Track 2 scrubbing",
        subtitleEs = "Incluye PDOL + limpieza de PAN y Track 2 simulado"
    ),
    RELAY_LATENCY(
        id = "relay_risk",
        titleEn = "Relay Latency Anomaly",
        titleEs = "Anomalía de latencia (Relay)",
        subtitleEn = "Injects 420 ms APDU delay to trigger risk warning",
        subtitleEs = "Inyecta 420 ms de demora APDU para disparar alerta"
    ),
    TRUNCATED_TLV(
        id = "bad_tlv",
        titleEn = "Truncated / Malformed TLV",
        titleEs = "TLV truncado / malformado",
        subtitleEn = "Tests safe parser bounds & untrusted response alert",
        subtitleEs = "Prueba el parser seguro ante payload corrupto"
    ),
    UNSUPPORTED_CARD(
        id = "unsupported",
        titleEn = "Unsupported Card (SW 6A82)",
        titleEs = "Tarjeta no soportada (6A82)",
        subtitleEn = "Non-EMV tag returning File Not Found on PPSE",
        subtitleEs = "Tag no EMV que devuelve 6A82 en SELECT PPSE"
    )
}

/**
 * Deterministic simulated card transport using synthetic, non-real test data.
 * Programmatically builds valid BER-TLV frames (except in TRUNCATED_TLV scenario).
 */
class SimulatedCardTransport(
    val scenario: SimulatedScenario
) : NfcTransport {

    override val isSimulated: Boolean = true
    override val scenarioName: String = scenario.titleEn
    override val transportLabel: String = "Simulated ISO 14443-4 (${scenario.id})"

    override fun transceive(command: ApduCommand): ApduResponse {
        return when (scenario) {
            SimulatedScenario.VISA_HAPPY_PATH -> handleVisa(command, latencyMs = 28L)
            SimulatedScenario.MASTERCARD_HAPPY_PATH -> handleMastercard(command)
            SimulatedScenario.RELAY_LATENCY -> handleVisa(command, latencyMs = if (command.stepType == EmvStepType.GET_PROCESSING_OPTIONS) 420L else 190L)
            SimulatedScenario.TRUNCATED_TLV -> handleTruncatedTlv(command)
            SimulatedScenario.UNSUPPORTED_CARD -> handleUnsupported()
        }
    }

    private fun handleVisa(command: ApduCommand, latencyMs: Long): ApduResponse {
        val visaAid = "A0000000031010".hexToBytes()
        val label = "VISA DEBIT".toByteArray(Charsets.US_ASCII)
        return when (command.stepType) {
            EmvStepType.SELECT_PPSE -> {
                val appTpl = tlv("61", tlv("4F", visaAid) + tlv("50", label) + tlv("87", byteArrayOf(0x01)))
                val payload = tlv("6F", tlv("84", EmvCommands.PPSE_NAME.toByteArray(Charsets.US_ASCII)) + tlv("A5", tlv("BF0C", appTpl)))
                ApduResponse(payload, StatusWord(0x90, 0x00), latencyMs)
            }
            EmvStepType.SELECT_AID -> {
                val payload = tlv(
                    "6F",
                    tlv("84", visaAid) +
                        tlv("A5", tlv("50", label) + tlv("5F2D", "es".toByteArray(Charsets.US_ASCII)) + tlv("87", byteArrayOf(0x01)))
                )
                ApduResponse(payload, StatusWord(0x90, 0x00), latencyMs + 6L)
            }
            EmvStepType.GET_PROCESSING_OPTIONS -> {
                // Synthetic AIP + AFL pointing to SFI 1, Record 1
                val payload = tlv("77", tlv("82", "1980".hexToBytes()) + tlv("94", "08010100".hexToBytes()))
                ApduResponse(payload, StatusWord(0x90, 0x00), latencyMs)
            }
            EmvStepType.READ_RECORD -> {
                // Synthetic test-only PAN (4111...1111), expiry, cardholder name, Track 2
                val record = tlv(
                    "70",
                    tlv("5A", "4111111111111111".hexToBytes()) +
                        tlv("5F24", "291231".hexToBytes()) +
                        tlv("5F20", "DEMO CARDHOLDER".toByteArray(Charsets.US_ASCII)) +
                        tlv("57", "4111111111111111D291220100000000000F".hexToBytes())
                )
                ApduResponse(record, StatusWord(0x90, 0x00), latencyMs + 4L)
            }
            else -> throw IOException("Unsupported simulated APDU step")
        }
    }

    private fun handleMastercard(command: ApduCommand): ApduResponse {
        val mcAid = "A0000000041010".hexToBytes()
        val label = "MASTERCARD".toByteArray(Charsets.US_ASCII)
        return when (command.stepType) {
            EmvStepType.SELECT_PPSE -> {
                val appTpl = tlv("61", tlv("4F", mcAid) + tlv("50", label) + tlv("87", byteArrayOf(0x01)))
                val payload = tlv("6F", tlv("84", EmvCommands.PPSE_NAME.toByteArray(Charsets.US_ASCII)) + tlv("A5", tlv("BF0C", appTpl)))
                ApduResponse(payload, StatusWord(0x90, 0x00), 34L)
            }
            EmvStepType.SELECT_AID -> {
                val payload = tlv(
                    "6F",
                    tlv("84", mcAid) +
                        tlv(
                            "A5",
                            tlv("50", label) +
                                tlv("9F12", "Debit Mastercard".toByteArray(Charsets.US_ASCII)) +
                                tlv("9F38", "9F1D08".hexToBytes()) +
                                tlv("5F2D", "esen".toByteArray(Charsets.US_ASCII))
                        )
                )
                ApduResponse(payload, StatusWord(0x90, 0x00), 39L)
            }
            EmvStepType.GET_PROCESSING_OPTIONS -> {
                val payload = tlv("77", tlv("82", "1980".hexToBytes()) + tlv("94", "08010100".hexToBytes()))
                ApduResponse(payload, StatusWord(0x90, 0x00), 42L)
            }
            EmvStepType.READ_RECORD -> {
                // Synthetic test-only Mastercard PAN (5500...0004)
                val record = tlv(
                    "70",
                    tlv("5A", "5500000000000004".hexToBytes()) +
                        tlv("5F24", "300831".hexToBytes()) +
                        tlv("57", "5500000000000004D300820100000000000F".hexToBytes()) +
                        tlv("9F26", "AABBCCDDEEFF0011".hexToBytes())
                )
                ApduResponse(record, StatusWord(0x90, 0x00), 31L)
            }
            else -> throw IOException("Unsupported simulated APDU step")
        }
    }

    private fun handleTruncatedTlv(command: ApduCommand): ApduResponse {
        val visaAid = "A0000000031010".hexToBytes()
        val label = "VISA TEST".toByteArray(Charsets.US_ASCII)
        return when (command.stepType) {
            EmvStepType.SELECT_PPSE -> {
                val appTpl = tlv("61", tlv("4F", visaAid) + tlv("50", label) + tlv("87", byteArrayOf(0x01)))
                val payload = tlv("6F", tlv("84", EmvCommands.PPSE_NAME.toByteArray(Charsets.US_ASCII)) + tlv("A5", tlv("BF0C", appTpl)))
                ApduResponse(payload, StatusWord(0x90, 0x00), 26L)
            }
            EmvStepType.SELECT_AID -> {
                // Intentionally declares 0x20 (32) bytes but only provides 4 bytes.
                val brokenPayload = "6F208407A000".hexToBytes()
                ApduResponse(brokenPayload, StatusWord(0x90, 0x00), 33L)
            }
            else -> ApduResponse(ByteArray(0), StatusWord(0x69, 0x85), 25L)
        }
    }

    private fun handleUnsupported(): ApduResponse =
        ApduResponse(ByteArray(0), StatusWord(0x6A, 0x82), 18L)

    private fun tlv(tagHex: String, value: ByteArray): ByteArray {
        val tagBytes = tagHex.hexToBytes()
        val lenBytes = if (value.size < 0x80) {
            byteArrayOf(value.size.toByte())
        } else {
            byteArrayOf(0x81.toByte(), value.size.toByte())
        }
        return tagBytes + lenBytes + value
    }
}
