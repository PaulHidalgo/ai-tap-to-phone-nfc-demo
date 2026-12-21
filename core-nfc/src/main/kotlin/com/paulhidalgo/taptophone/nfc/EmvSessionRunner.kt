package com.paulhidalgo.taptophone.nfc

import com.paulhidalgo.taptophone.emv.ApduCommand
import com.paulhidalgo.taptophone.emv.BerTlvParser
import com.paulhidalgo.taptophone.emv.CardScheme
import com.paulhidalgo.taptophone.emv.DetectedApplication
import com.paulhidalgo.taptophone.emv.EmvCommands
import com.paulhidalgo.taptophone.emv.EmvExchange
import com.paulhidalgo.taptophone.emv.EmvSessionResult
import com.paulhidalgo.taptophone.emv.HexUtils.toAsciiSafe
import com.paulhidalgo.taptophone.emv.HexUtils.toHex
import java.util.UUID

/**
 * Orchestrates a safe, read-only EMV contactless inspection flow:
 * SELECT PPSE -> SELECT AID -> GPO (empty PDOL) -> optional READ RECORD (for demo/simulated metadata).
 *
 * Never requests cryptograms, PIN/CVM verification, or payment authorization.
 */
class EmvSessionRunner(
    private val readSampleRecordAfterGpo: Boolean = true
) {
    fun run(
        transport: NfcTransport,
        amountDisplay: String
    ): EmvSessionResult {
        val sessionId = UUID.randomUUID().toString().take(8).uppercase()
        val startedAt = System.currentTimeMillis()
        val exchanges = mutableListOf<EmvExchange>()
        val detectedApps = mutableListOf<DetectedApplication>()
        var selectedApp: DetectedApplication? = null
        var fatalError: String? = null
        var completed = false

        fun executeStep(command: ApduCommand): EmvExchange {
            val idx = exchanges.size + 1
            return try {
                val response = transport.transceive(command)
                val tlv = BerTlvParser.parse(response.payload)
                val ex = EmvExchange(
                    index = idx,
                    command = command,
                    response = response,
                    tlvResult = tlv
                )
                exchanges.add(ex)
                ex
            } catch (e: Exception) {
                val ex = EmvExchange(
                    index = idx,
                    command = command,
                    response = null,
                    tlvResult = BerTlvParser.parse(ByteArray(0)),
                    error = e.message ?: e::class.simpleName ?: "Transport failure"
                )
                exchanges.add(ex)
                ex
            }
        }

        // 1. SELECT PPSE
        val ppseEx = executeStep(EmvCommands.selectPpse())
        if (ppseEx.error != null) {
            fatalError = ppseEx.error
        } else if (ppseEx.response?.statusWord?.isSuccess == true && !ppseEx.tlvResult.isMalformed) {
            val appTemplates = ppseEx.tlvResult.nodes.flatMap { it.findAll("61") }
            for (tpl in appTemplates) {
                val aidHex = tpl.findFirst("4F")?.value?.toHex(spaced = false) ?: continue
                val label = tpl.findFirst("50")?.value?.toAsciiSafe()?.trim()?.takeIf { it.isNotEmpty() }
                val priority = tpl.findFirst("87")?.value?.firstOrNull()?.let { it.toInt() and 0x0F }
                detectedApps.add(
                    DetectedApplication(
                        aidHex = aidHex,
                        label = label,
                        priority = priority,
                        scheme = CardScheme.fromAid(aidHex)
                    )
                )
            }
            detectedApps.sortBy { it.priority ?: Int.MAX_VALUE }
        }

        // 2. SELECT highest-priority AID (if discovered)
        val firstApp = detectedApps.firstOrNull()
        if (fatalError == null && firstApp != null) {
            val aidEx = executeStep(EmvCommands.selectAid(firstApp.aidHex, firstApp.label))
            if (aidEx.error != null) {
                fatalError = aidEx.error
            } else if (aidEx.response?.statusWord?.isSuccess == true) {
                selectedApp = firstApp

                // 3. Minimal read-only GET PROCESSING OPTIONS (empty PDOL)
                val gpoEx = executeStep(EmvCommands.getProcessingOptionsEmptyPdol())
                if (gpoEx.error != null) {
                    fatalError = gpoEx.error
                } else {
                    // 4. Optional single read of SFI 1 / Rec 1 when AFL is present and enabled
                    if (readSampleRecordAfterGpo && gpoEx.response?.statusWord?.isSuccess == true) {
                        val aflNode = gpoEx.tlvResult.nodes.firstNotNullOfOrNull { it.findFirst("94") }
                        val firstSfi = aflNode?.value?.takeIf { it.size >= 4 }?.let { (it[0].toInt() and 0xFF) ushr 3 }
                        val firstRec = aflNode?.value?.takeIf { it.size >= 4 }?.let { it[1].toInt() and 0xFF }
                        if (firstSfi != null && firstSfi in 1..30 && firstRec != null && firstRec in 1..255) {
                            executeStep(EmvCommands.readRecord(firstSfi, firstRec))
                        }
                    }
                    completed = !gpoEx.tlvResult.isMalformed && !ppseEx.tlvResult.isMalformed && !aidEx.tlvResult.isMalformed
                }
            }
        }

        val totalLatency = exchanges.sumOf { it.response?.latencyMs ?: 0L }
            .coerceAtLeast(System.currentTimeMillis() - startedAt)

        return EmvSessionResult(
            sessionId = sessionId,
            amountDisplay = amountDisplay,
            isSimulated = transport.isSimulated,
            scenarioName = transport.scenarioName,
            transportLabel = transport.transportLabel,
            startedAtEpochMs = startedAt,
            totalLatencyMs = totalLatency,
            exchanges = exchanges,
            detectedApps = detectedApps,
            selectedApp = selectedApp,
            completedReadOnlyFlow = completed,
            fatalError = fatalError
        )
    }
}
